/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.validator;

import lombok.NonNull;
import org.openmrs.annotation.Handler;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.validator.ValidateUtil;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

/**
 * Runs whenever a party is saved or voided through the service.
 */
@Handler(supports = Party.class, order = 50)
public class PartyValidator implements Validator {
	
	@Override
	public boolean supports(@NonNull Class<?> clazz) {
		return Party.class.isAssignableFrom(clazz);
	}
	
	@Override
	public void validate(@NonNull Object target, @NonNull Errors errors) {
		Party party = (Party) target;
		if (party.getLocation() == null && party.getStockSource() == null) {
			errors.reject("stockmanagement.party.locationorstocksource.required");
		}
		ValidateUtil.validateFieldLengths(errors, Party.class, "voidReason");
	}
}

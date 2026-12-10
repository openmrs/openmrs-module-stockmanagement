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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Errors;

public class PartyValidatorTest extends BaseModuleContextSensitiveTest {
	
	private final PartyValidator validator = new PartyValidator();
	
	private Party party;
	
	@BeforeEach
	public void setup() {
		party = new Party();
	}
	
	@Test
	public void validate_shouldAcceptAPartyWithALocation() {
		party.setLocation(new Location());
		
		assertFalse(validate().hasErrors());
	}
	
	@Test
	public void validate_shouldAcceptAPartyWithAStockSource() {
		party.setStockSource(new StockSource());
		
		assertFalse(validate().hasErrors());
	}
	
	@Test
	public void validate_shouldRejectAPartyWithNeitherLocationNorStockSource() {
		Errors errors = validate();
		
		assertEquals("stockmanagement.party.locationorstocksource.required", errors.getGlobalError().getCode());
	}
	
	@Test
	public void validate_shouldRejectAVoidReasonLongerThanItsColumn() {
		party.setLocation(new Location());
		party.setVoidReason(StringUtils.repeat("x", 256));
		
		assertEquals("error.exceededMaxLengthOfField", validate().getFieldError("voidReason").getCode());
	}
	
	private Errors validate() {
		Errors errors = new BeanPropertyBindingResult(party, "party");
		validator.validate(party, errors);
		return errors;
	}
}

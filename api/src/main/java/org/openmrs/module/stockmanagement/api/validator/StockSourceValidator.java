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

import java.util.function.Function;

import lombok.NonNull;
import org.apache.commons.lang3.StringUtils;
import org.openmrs.annotation.Handler;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.StockSourceService;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockSourceSearch;
import org.openmrs.validator.ValidateUtil;
import org.springframework.validation.Errors;
import org.springframework.validation.ValidationUtils;
import org.springframework.validation.Validator;

/**
 * Runs whenever a stock source is saved or voided through the service.
 */
@Handler(supports = StockSource.class, order = 50)
public class StockSourceValidator implements Validator {
	
	@Override
	public boolean supports(@NonNull Class<?> clazz) {
		return StockSource.class.isAssignableFrom(clazz);
	}
	
	@Override
	public void validate(@NonNull Object target, @NonNull Errors errors) {
		ValidationUtils.rejectIfEmptyOrWhitespace(errors, "name", "stockmanagement.stocksource.name.required");
		ValidationUtils.rejectIfEmptyOrWhitespace(errors, "acronym", "stockmanagement.stocksource.acronym.required");
		ValidationUtils.rejectIfEmpty(errors, "sourceType", "stockmanagement.stocksource.sourcetype.required");
		
		ValidateUtil.validateFieldLengths(errors, StockSource.class, "name", "acronym", "voidReason");
		
		// Voided stock sources may share a name, so that duplicates can be voided and their names reused.
		if (!((StockSource) target).getVoided()) {
			rejectIfTaken((StockSource) target, errors, "name", StockSource::getName);
			rejectIfTaken((StockSource) target, errors, "acronym", StockSource::getAcronym);
		}
	}
	
	private void rejectIfTaken(StockSource stockSource, Errors errors, String field, Function<StockSource, String> getter) {
		String value = StringUtils.trimToNull(getter.apply(stockSource));
		if (value == null) {
			return;
		}
		
		// Saving needs only the privilege to change stock sources, not the one to view them.
		Context.addProxyPrivilege(Privileges.APP_STOCKMANAGEMENT_STOCKSOURCES);
		try {
			Context.getService(StockSourceService.class).getStockSources(StockSourceSearch.builder().query(value).build())
			        .stream().filter(other -> !other.getUuid().equals(stockSource.getUuid()))
			        .filter(other -> value.equalsIgnoreCase(StringUtils.trim(getter.apply(other)))).findFirst()
			        .ifPresent(other -> errors.rejectValue(field, "stockmanagement.stocksource." + field + ".duplicate",
			            new Object[] { getter.apply(other), other.getName() }, null));
		}
		finally {
			Context.removeProxyPrivilege(Privileges.APP_STOCKMANAGEMENT_STOCKSOURCES);
		}
	}
}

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
import org.openmrs.Concept;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Errors;

public class StockSourceValidatorTest extends BaseModuleContextSensitiveTest {
	
	private final StockSourceValidator validator = new StockSourceValidator();
	
	private StockSource stockSource;
	
	@BeforeEach
	public void setup() {
		stockSource = new StockSource();
		stockSource.setName("Medical Stores");
		stockSource.setAcronym("NMS");
		stockSource.setSourceType(new Concept());
	}
	
	@Test
	public void validate_shouldAcceptACompleteStockSource() {
		assertFalse(validate().hasErrors());
	}
	
	@Test
	public void validate_shouldRejectABlankName() {
		stockSource.setName(" ");
		
		assertEquals("stockmanagement.stocksource.name.required", validate().getFieldError("name").getCode());
	}
	
	@Test
	public void validate_shouldRejectABlankAcronym() {
		stockSource.setAcronym(" ");
		
		assertEquals("stockmanagement.stocksource.acronym.required", validate().getFieldError("acronym").getCode());
	}
	
	@Test
	public void validate_shouldRejectAMissingSourceType() {
		stockSource.setSourceType(null);
		
		assertEquals("stockmanagement.stocksource.sourcetype.required", validate().getFieldError("sourceType").getCode());
	}
	
	@Test
	public void validate_shouldRejectTextLongerThanItsColumn() {
		String tooLong = StringUtils.repeat("x", 256);
		stockSource.setName(tooLong);
		stockSource.setAcronym(tooLong);
		stockSource.setVoidReason(tooLong);
		
		Errors errors = validate();
		
		assertEquals("error.exceededMaxLengthOfField", errors.getFieldError("name").getCode());
		assertEquals("error.exceededMaxLengthOfField", errors.getFieldError("acronym").getCode());
		assertEquals("error.exceededMaxLengthOfField", errors.getFieldError("voidReason").getCode());
	}
	
	private Errors validate() {
		Errors errors = new BeanPropertyBindingResult(stockSource, "stockSource");
		validator.validate(stockSource, errors);
		return errors;
	}
}

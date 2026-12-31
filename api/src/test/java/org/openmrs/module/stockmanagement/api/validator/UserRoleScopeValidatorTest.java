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

import java.util.Date;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.time.DateUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Errors;

public class UserRoleScopeValidatorTest extends BaseModuleContextSensitiveTest {
	
	private final UserRoleScopeValidator validator = new UserRoleScopeValidator();
	
	private UserRoleScope userRoleScope;
	
	@BeforeEach
	public void setup() {
		userRoleScope = new UserRoleScope();
		userRoleScope.setUser(new User(501));
		userRoleScope.setRole(new Role("Provider"));
		userRoleScope.setPermanent(false);
		userRoleScope.setEnabled(true);
		Date today = new Date();
		userRoleScope.setActiveFrom(today);
		userRoleScope.setActiveTo(DateUtils.addDays(today, 5));
	}
	
	@Test
	public void validate_shouldAcceptACompleteUserRoleScope() {
		assertFalse(validate().hasErrors());
	}
	
	@Test
	public void validate_shouldAcceptOpenEndedDateBoundsWhenNotPermanent() {
		userRoleScope.setActiveTo(null);
		assertFalse(validate().hasErrors());
		
		userRoleScope.setActiveFrom(null);
		userRoleScope.setActiveTo(new Date());
		assertFalse(validate().hasErrors());
	}
	
	@Test
	public void validate_shouldRejectMissingUser() {
		userRoleScope.setUser(null);
		
		assertEquals("stockmanagement.userrolescopes.user.required", validate().getFieldError("user").getCode());
	}
	
	@Test
	public void validate_shouldRejectMissingRole() {
		userRoleScope.setRole(null);
		
		assertEquals("stockmanagement.userrolescopes.role.required", validate().getFieldError("role").getCode());
	}
	
	@Test
	public void validate_shouldRejectActiveFromAfterActiveToWhenNotPermanent() {
		Date today = new Date();
		userRoleScope.setPermanent(false);
		userRoleScope.setActiveFrom(DateUtils.addDays(today, 2));
		userRoleScope.setActiveTo(today);
		
		assertEquals("stockmanagement.userrolescopes.activefrom.after.to", validate().getFieldError("activeFrom").getCode());
	}
	
	@Test
	public void validate_shouldIgnoreInvertedDatesWhenPermanent() {
		Date today = new Date();
		userRoleScope.setPermanent(true);
		userRoleScope.setActiveFrom(DateUtils.addDays(today, 2));
		userRoleScope.setActiveTo(today);
		
		assertFalse(validate().hasErrors());
	}
	
	@Test
	public void validate_shouldRejectVoidReasonLongerThanColumn() {
		userRoleScope.setVoidReason(StringUtils.repeat("x", 256));
		
		assertEquals("error.exceededMaxLengthOfField", validate().getFieldError("voidReason").getCode());
	}
	
	private Errors validate() {
		Errors errors = new BeanPropertyBindingResult(userRoleScope, "userRoleScope");
		validator.validate(userRoleScope, errors);
		return errors;
	}
}

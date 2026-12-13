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
	
	private UserRoleScope scope;
	
	@BeforeEach
	public void setup() {
		scope = new UserRoleScope();
		scope.setUser(new User());
		scope.setRole(new Role("Test Role"));
		scope.setPermanent(true);
		scope.setEnabled(true);
	}
	
	@Test
	public void validate_shouldAcceptACompletePermanentAndDateBoundedScope() {
		assertFalse(validate().hasErrors());
		
		Date today = new Date();
		scope.setPermanent(false);
		scope.setActiveFrom(today);
		scope.setActiveTo(today);
		assertFalse(validate().hasErrors());
		
		scope.setActiveTo(DateUtils.addDays(today, 3));
		assertFalse(validate().hasErrors());
		
		scope.setActiveTo(null);
		assertFalse(validate().hasErrors());
		
		scope.setActiveFrom(null);
		scope.setActiveTo(today);
		assertFalse(validate().hasErrors());
	}
	
	@Test
	public void validate_shouldRejectAMissingUser() {
		scope.setUser(null);
		
		assertEquals("stockmanagement.userrolescopes.user.required", validate().getFieldError("user").getCode());
	}
	
	@Test
	public void validate_shouldRejectAMissingOrBlankRole() {
		scope.setRole(null);
		
		assertEquals("stockmanagement.userrolescopes.role.required", validate().getFieldError("role").getCode());
		
		scope.setRole(new Role("   "));
		assertEquals("stockmanagement.userrolescopes.role.required", validate().getFieldError("role").getCode());
	}
	
	@Test
	public void validate_shouldRejectActiveFromAfterActiveTo() {
		Date now = new Date();
		scope.setPermanent(false);
		scope.setActiveFrom(DateUtils.addDays(now, 2));
		scope.setActiveTo(now);
		
		assertEquals("stockmanagement.userrolescopes.activefrom.after.to", validate().getFieldError("activeFrom").getCode());
	}
	
	@Test
	public void validate_shouldIgnoreInvertedDatesWhenPermanentIsTrue() {
		Date now = new Date();
		scope.setPermanent(true);
		scope.setActiveFrom(DateUtils.addDays(now, 2));
		scope.setActiveTo(now);
		
		assertFalse(validate().hasErrors());
	}
	
	@Test
	public void validate_shouldRejectVoidReasonLongerThanItsColumn() {
		scope.setVoidReason(StringUtils.repeat("x", 256));
		
		assertEquals("error.exceededMaxLengthOfField", validate().getFieldError("voidReason").getCode());
	}
	
	private Errors validate() {
		Errors errors = new BeanPropertyBindingResult(scope, "userRoleScope");
		validator.validate(scope, errors);
		return errors;
	}
}

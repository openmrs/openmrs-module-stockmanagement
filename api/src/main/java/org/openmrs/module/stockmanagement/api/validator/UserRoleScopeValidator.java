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
import org.apache.commons.lang3.StringUtils;
import org.openmrs.annotation.Handler;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.validator.ValidateUtil;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

/**
 * Validates {@link UserRoleScope} entities whenever they are saved or voided through the service.
 */
@Handler(supports = UserRoleScope.class, order = 50)
public class UserRoleScopeValidator implements Validator {
	
	@Override
	public boolean supports(@NonNull Class<?> clazz) {
		return UserRoleScope.class.isAssignableFrom(clazz);
	}
	
	@Override
	public void validate(@NonNull Object target, @NonNull Errors errors) {
		UserRoleScope userRoleScope = (UserRoleScope) target;
		if (userRoleScope.getUser() == null) {
			errors.rejectValue("user", "stockmanagement.userrolescopes.user.required");
		}
		if (userRoleScope.getRole() == null || StringUtils.isBlank(userRoleScope.getRole().getRole())) {
			errors.rejectValue("role", "stockmanagement.userrolescopes.role.required");
		}
		
		if (!userRoleScope.getVoided() && !userRoleScope.getPermanent() && userRoleScope.getActiveFrom() != null
		        && userRoleScope.getActiveTo() != null && userRoleScope.getActiveFrom().after(userRoleScope.getActiveTo())) {
			errors.rejectValue("activeFrom", "stockmanagement.userrolescopes.activefrom.after.to");
		}
		
		ValidateUtil.validateFieldLengths(errors, UserRoleScope.class, "voidReason");
	}
}

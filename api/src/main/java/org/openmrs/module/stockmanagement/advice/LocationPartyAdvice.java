/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.advice;

import java.lang.reflect.Method;

import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.PartyService;
import org.springframework.aop.AfterReturningAdvice;

/**
 * Gives a location its party when the location is saved.
 */
public class LocationPartyAdvice implements AfterReturningAdvice {
	
	@Override
	public void afterReturning(Object returnValue, Method method, Object[] args, Object target) {
		if ("saveLocation".equals(method.getName())) {
			Context.getService(PartyService.class).createMissingParties();
		}
	}
}

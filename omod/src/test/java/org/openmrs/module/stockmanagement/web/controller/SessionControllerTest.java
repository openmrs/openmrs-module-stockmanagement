/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.web.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collection;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.EntityUtil;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.UserRoleScopeService;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.module.webservices.rest.SimpleObject;
import org.openmrs.util.PrivilegeConstants;
import org.openmrs.web.test.jupiter.BaseModuleWebContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

public class SessionControllerTest extends BaseModuleWebContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	@Autowired
	private UserRoleScopeService userRoleScopeService;
	
	private final SessionController controller = new SessionController();
	
	@BeforeEach
	public void setup() throws Exception {
		initializeInMemoryDatabase();
		executeDataSet(EntityUtil.STOCK_MANAGEMENT_DATA_SET);
	}
	
	@Test
	public void get_shouldReturnEmptyPrivilegesForUserWithoutStockManagementPrivileges() {
		UserService userService = Context.getUserService();
		Privilege privilege = userService.getPrivilege(PrivilegeConstants.GET_LOCATIONS);
		Role role = new Role("Non stock role " + UUID.randomUUID().toString().substring(0, 6), "Non stock");
		role.addPrivilege(privilege);
		userService.saveRole(role);
		
		User user = createUser("session_nonstock_" + UUID.randomUUID().toString().substring(0, 6), role);
		Context.flushSession();
		Context.logout();
		Context.authenticate(user.getUsername(), PASSWORD);
		
		SimpleObject result = (SimpleObject) controller.get(new ServletWebRequest(new MockHttpServletRequest()));
		assertNotNull(result);
		Collection<?> privileges = (Collection<?>) result.get("privileges");
		assertNotNull(privileges);
		assertTrue(privileges.isEmpty());
	}
	
	@Test
	public void get_shouldReturnScopedPrivilegesForAuthenticatedStockUser() {
		UserService userService = Context.getUserService();
		Privilege stockPrivilege = userService.getPrivilege(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS);
		if (stockPrivilege == null) {
			stockPrivilege = userService
			        .savePrivilege(new Privilege(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS, "View stock operations"));
		}
		Role role = new Role("Stock session role " + UUID.randomUUID().toString().substring(0, 6), "Stock viewer");
		role.addPrivilege(stockPrivilege);
		userService.saveRole(role);
		
		User user = createUser("session_stock_" + UUID.randomUUID().toString().substring(0, 6), role);
		Location location = Context.getLocationService().getLocation(1);
		
		UserRoleScope scope = new UserRoleScope();
		scope.setUser(user);
		scope.setRole(role);
		scope.setPermanent(true);
		scope.setEnabled(true);
		UserRoleScopeLocation scopeLocation = new UserRoleScopeLocation();
		scopeLocation.setLocation(location);
		scopeLocation.setEnableDescendants(false);
		scope.addUserRoleScopeLocation(scopeLocation);
		UserRoleScopeOperationType scopeOperationType = new UserRoleScopeOperationType();
		scopeOperationType.setStockOperationType(StockOperationType.RECEIPT);
		scope.addUserRoleScopeOperationType(scopeOperationType);
		userRoleScopeService.saveUserRoleScope(scope);
		Context.flushSession();
		
		Context.logout();
		Context.authenticate(user.getUsername(), PASSWORD);
		
		SimpleObject result = (SimpleObject) controller.get(new ServletWebRequest(new MockHttpServletRequest()));
		Collection<?> privileges = (Collection<?>) result.get("privileges");
		assertEquals(1, privileges.size());
	}
	
	private User createUser(String username, Role role) {
		Person person = new Person();
		person.addName(new PersonName("Session", null, "Tester"));
		person.setGender("F");
		User user = new User(Context.getPersonService().savePerson(person));
		user.setUsername(username);
		user.addRole(role);
		return Context.getUserService().createUser(user, PASSWORD);
	}
}

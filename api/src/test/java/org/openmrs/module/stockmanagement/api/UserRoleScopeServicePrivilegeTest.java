/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.openmrs.Location;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class UserRoleScopeServicePrivilegeTest extends BaseModuleContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	@Autowired
	private UserRoleScopeService userRoleScopeService;
	
	private User scopedUser;
	
	private Location location;
	
	private UserRoleScope scope;
	
	@BeforeEach
	public void saveAUserRoleScope() {
		UserService userService = Context.getUserService();
		Role role = userService.getRole("Provider");
		scopedUser = createUser("scoped_target_" + UUID.randomUUID().toString().substring(0, 8), role);
		location = Context.getLocationService().getLocation(1);
		
		scope = new UserRoleScope();
		scope.setUser(scopedUser);
		scope.setRole(role);
		scope.setPermanent(true);
		scope.setEnabled(true);
		UserRoleScopeLocation scopeLoc = new UserRoleScopeLocation();
		scopeLoc.setUserRoleScope(scope);
		scopeLoc.setLocation(location);
		scope.setUserRoleScopeLocations(new LinkedHashSet<>(Collections.singletonList(scopeLoc)));
		UserRoleScopeOperationType scopeOp = new UserRoleScopeOperationType();
		scopeOp.setUserRoleScope(scope);
		scopeOp.setStockOperationType(StockOperationType.RECEIPT);
		scope.setUserRoleScopeOperationTypes(new LinkedHashSet<>(Collections.singletonList(scopeOp)));
		scope = userRoleScopeService.saveUserRoleScope(scope);
	}
	
	@Test
	public void shouldLetAUserWithOnlyTheViewPrivilegeReadButNotChangeUserRoleScopes() {
		loginWithOnly(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES);
		
		assertAllowed(() -> userRoleScopeService.getUserRoleScope(scope.getId()));
		assertAllowed(() -> userRoleScopeService.getUserRoleScopeByUuid(scope.getUuid()));
		assertAllowed(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build()));
		assertAllowed(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build(), 0, 1));
		assertAllowed(() -> userRoleScopeService.countUserRoleScopes(UserRoleScopeSearch.builder().build()));
		assertAllowed(() -> userRoleScopeService.getActiveUsersAssignedForScope(location.getId(),
		    Collections.singletonList("Provider")));
		assertAllowed(() -> userRoleScopeService.userHasStockManagementPrivilege(scopedUser, location,
		    StockOperationType.RECEIPT, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertAllowed(() -> userRoleScopeService.getPrivilegeScopes(scopedUser, location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertAllowed(() -> userRoleScopeService.getPrivilegeScopes(scopedUser, location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS)));
		assertAllowed(() -> userRoleScopeService.getCurrentUserSessionInfo());
		assertAllowed(() -> userRoleScopeService.currentUserHasStockManagementPrivilege(location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertAllowed(() -> userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertAllowed(() -> userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS)));
		assertAllowed(() -> userRoleScopeService.getCurrentUserRecordPrivilegeFilters(location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertRefused(() -> userRoleScopeService.saveUserRoleScope(scope));
		assertRefused(() -> userRoleScopeService.voidUserRoleScope(scope, "Revoked"));
	}
	
	@Test
	public void shouldLetAUserWithOnlyTheMutatePrivilegeChangeButNotReadUserRoleScopes() {
		loginWithOnly(Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE);
		
		assertAllowed(() -> userRoleScopeService.saveUserRoleScope(scope));
		assertAllowed(() -> userRoleScopeService.voidUserRoleScope(scope, "Revoked"));
		assertAllowed(() -> userRoleScopeService.getCurrentUserSessionInfo());
		assertRefused(() -> userRoleScopeService.getUserRoleScope(scope.getId()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopeByUuid(scope.getUuid()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build(), 0, 1));
		assertRefused(() -> userRoleScopeService.countUserRoleScopes(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.getActiveUsersAssignedForScope(location.getId(),
		    Collections.singletonList("Provider")));
		assertRefused(() -> userRoleScopeService.userHasStockManagementPrivilege(scopedUser, location,
		    StockOperationType.RECEIPT, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(scopedUser, location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(scopedUser, location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS)));
	}
	
	@Test
	public void shouldLetAnOrdinaryAuthenticatedUserCheckOwnPermissionsButNotAccessOthersScopes() {
		loginWithOnly(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS);
		
		assertAllowed(() -> userRoleScopeService.getCurrentUserSessionInfo());
		assertAllowed(() -> userRoleScopeService.currentUserHasStockManagementPrivilege(location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertAllowed(() -> userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertAllowed(() -> userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS)));
		assertAllowed(() -> userRoleScopeService.getCurrentUserRecordPrivilegeFilters(location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		
		assertRefused(() -> userRoleScopeService.getUserRoleScope(scope.getId()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopeByUuid(scope.getUuid()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build(), 0, 1));
		assertRefused(() -> userRoleScopeService.countUserRoleScopes(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.saveUserRoleScope(scope));
		assertRefused(() -> userRoleScopeService.voidUserRoleScope(scope, "Revoked"));
		assertRefused(() -> userRoleScopeService.getActiveUsersAssignedForScope(location.getId(),
		    Collections.singletonList("Provider")));
		assertRefused(() -> userRoleScopeService.userHasStockManagementPrivilege(scopedUser, location,
		    StockOperationType.RECEIPT, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(scopedUser, location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(scopedUser, location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS)));
	}
	
	@Test
	public void shouldRefuseUnauthenticatedCallsToEveryServiceMethod() {
		Context.logout();
		
		assertRefused(() -> userRoleScopeService.getUserRoleScope(scope.getId()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopeByUuid(scope.getUuid()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build(), 0, 1));
		assertRefused(() -> userRoleScopeService.countUserRoleScopes(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.saveUserRoleScope(scope));
		assertRefused(() -> userRoleScopeService.voidUserRoleScope(scope, "Revoked"));
		assertRefused(() -> userRoleScopeService.getActiveUsersAssignedForScope(location.getId(),
		    Collections.singletonList("Provider")));
		assertRefused(() -> userRoleScopeService.userHasStockManagementPrivilege(scopedUser, location,
		    StockOperationType.RECEIPT, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(scopedUser, location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(scopedUser, location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS)));
		assertRefused(() -> userRoleScopeService.getCurrentUserSessionInfo());
		assertRefused(() -> userRoleScopeService.currentUserHasStockManagementPrivilege(location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertRefused(() -> userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertRefused(() -> userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS)));
		assertRefused(() -> userRoleScopeService.getCurrentUserRecordPrivilegeFilters(location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
	}
	
	private void assertAllowed(Executable call) {
		assertDoesNotThrow(call);
	}
	
	private void assertRefused(Executable call) {
		assertThrows(APIAuthenticationException.class, call);
	}
	
	private void loginWithOnly(String privilegeName) {
		UserService userService = Context.getUserService();
		Privilege privilege = userService.getPrivilege(privilegeName);
		if (privilege == null) {
			privilege = userService.savePrivilege(new Privilege(privilegeName, privilegeName));
		}
		Role role = new Role("Scope priv " + UUID.randomUUID().toString().substring(0, 8), "Single privilege role");
		role.addPrivilege(privilege);
		userService.saveRole(role);
		
		User user = createUser("priv_tester_" + UUID.randomUUID().toString().substring(0, 8), role);
		Context.flushSession();
		Context.logout();
		Context.authenticate(user.getUsername(), PASSWORD);
	}
	
	private User createUser(String username, Role role) {
		Person person = new Person();
		person.addName(new PersonName("Test", null, "User"));
		person.setGender("F");
		User user = new User(Context.getPersonService().savePerson(person));
		user.setUsername(username);
		user.addRole(role);
		return Context.getUserService().createUser(user, PASSWORD);
	}
}

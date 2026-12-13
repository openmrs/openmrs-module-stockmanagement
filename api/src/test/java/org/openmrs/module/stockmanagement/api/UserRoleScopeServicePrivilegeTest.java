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
import org.openmrs.module.stockmanagement.EntityUtil;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.openmrs.util.PrivilegeConstants;
import org.springframework.beans.factory.annotation.Autowired;

public class UserRoleScopeServicePrivilegeTest extends BaseModuleContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	@Autowired
	private UserRoleScopeService userRoleScopeService;
	
	private UserRoleScope scope;
	
	private User targetUser;
	
	private Role targetRole;
	
	private Location location;
	
	@BeforeEach
	public void setupScope() throws Exception {
		initializeInMemoryDatabase();
		executeDataSet(EntityUtil.STOCK_MANAGEMENT_DATA_SET);
		
		location = Context.getLocationService().getLocation(1);
		targetRole = Context.getUserService().getRole("Provider");
		targetUser = createUser("scope_target_" + UUID.randomUUID().toString().substring(0, 6), targetRole);
		scope = newScope();
		userRoleScopeService.saveUserRoleScope(scope);
		Context.flushSession();
	}
	
	@Test
	public void shouldLetAUserWithOnlyViewPrivilegeReadScopesButNotMutate() {
		loginWithOnly(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES);
		
		assertAllowed(() -> userRoleScopeService.getUserRoleScope(scope.getId()));
		assertAllowed(() -> userRoleScopeService.getUserRoleScopeByUuid(scope.getUuid()));
		assertAllowed(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build()));
		assertAllowed(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build(), 0, 1));
		assertAllowed(() -> userRoleScopeService.getUserRoleScopeCount(UserRoleScopeSearch.builder().build()));
		assertAllowed(() -> userRoleScopeService.getActiveUsersAssignedForScope(location.getId(),
		    Collections.singletonList(targetRole.getRole())));
		assertAllowed(() -> userRoleScopeService.userHasStockManagementPrivilege(targetUser, location,
		    StockOperationType.RECEIPT, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertAllowed(() -> userRoleScopeService.getPrivilegeScopes(targetUser, location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertAllowed(() -> userRoleScopeService.getPrivilegeScopes(targetUser, location, StockOperationType.RECEIPT,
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
		
		assertRefused(() -> userRoleScopeService.saveUserRoleScope(newScope()));
		assertRefused(() -> userRoleScopeService.voidUserRoleScope(scope, "Closing"));
	}
	
	@Test
	public void shouldLetAUserWithOnlyMutatePrivilegeChangeScopesButNotReadThem() {
		loginWithOnly(Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE);
		
		UserRoleScope newScope = newScope();
		assertAllowed(() -> userRoleScopeService.saveUserRoleScope(newScope));
		assertAllowed(() -> userRoleScopeService.voidUserRoleScope(newScope, "Closing"));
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
		assertRefused(() -> userRoleScopeService.getUserRoleScopeCount(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.userHasStockManagementPrivilege(targetUser, location,
		    StockOperationType.RECEIPT, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(targetUser, location, StockOperationType.RECEIPT,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(targetUser, location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS)));
		assertRefused(() -> userRoleScopeService.getActiveUsersAssignedForScope(location.getId(),
		    Collections.singletonList(targetRole.getRole())));
	}
	
	@Test
	public void shouldLetAnOperationalStockUserCheckOwnPermissionsButNotManageOrInspectOthersScopes() {
		loginWithOnly(Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE);
		
		assertAllowed(() -> userRoleScopeService.getCurrentUserSessionInfo());
		assertAllowed(() -> userRoleScopeService.currentUserHasStockManagementPrivilege(location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertAllowed(() -> userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertAllowed(() -> userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE)));
		assertAllowed(() -> userRoleScopeService.getCurrentUserRecordPrivilegeFilters(location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		
		assertRefused(() -> userRoleScopeService.getUserRoleScope(scope.getId()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopeByUuid(scope.getUuid()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build(), 0, 1));
		assertRefused(() -> userRoleScopeService.getUserRoleScopeCount(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.userHasStockManagementPrivilege(targetUser, location,
		    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(targetUser, location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(targetUser, location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE)));
		assertRefused(() -> userRoleScopeService.getActiveUsersAssignedForScope(location.getId(),
		    Collections.singletonList(targetRole.getRole())));
		assertRefused(() -> userRoleScopeService.saveUserRoleScope(newScope()));
		assertRefused(() -> userRoleScopeService.voidUserRoleScope(scope, "Closing"));
	}
	
	@Test
	public void shouldLetUserWithNonStockPrivilegeCheckOwnPermissionsButRefuseAdminScopeMethods() {
		loginWithOnly(PrivilegeConstants.GET_LOCATIONS);
		
		assertAllowed(() -> userRoleScopeService.getCurrentUserSessionInfo());
		assertAllowed(() -> userRoleScopeService.currentUserHasStockManagementPrivilege(location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertAllowed(() -> userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertAllowed(() -> userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE)));
		assertAllowed(() -> userRoleScopeService.getCurrentUserRecordPrivilegeFilters(location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		
		assertRefused(() -> userRoleScopeService.getUserRoleScope(scope.getId()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopeByUuid(scope.getUuid()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build(), 0, 1));
		assertRefused(() -> userRoleScopeService.getUserRoleScopeCount(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.saveUserRoleScope(newScope()));
		assertRefused(() -> userRoleScopeService.voidUserRoleScope(scope, "Closing"));
		assertRefused(() -> userRoleScopeService.userHasStockManagementPrivilege(targetUser, location,
		    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(targetUser, location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(targetUser, location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE)));
		assertRefused(() -> userRoleScopeService.getActiveUsersAssignedForScope(location.getId(),
		    Collections.singletonList(targetRole.getRole())));
	}
	
	@Test
	public void shouldRefuseEveryMethodWhenNotAuthenticated() {
		Context.logout();
		
		assertRefused(() -> userRoleScopeService.getUserRoleScope(scope.getId()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopeByUuid(scope.getUuid()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build(), 0, 1));
		assertRefused(() -> userRoleScopeService.getUserRoleScopeCount(UserRoleScopeSearch.builder().build()));
		assertRefused(() -> userRoleScopeService.saveUserRoleScope(newScope()));
		assertRefused(() -> userRoleScopeService.voidUserRoleScope(scope, "Closing"));
		assertRefused(() -> userRoleScopeService.userHasStockManagementPrivilege(targetUser, location,
		    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(targetUser, location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertRefused(() -> userRoleScopeService.getPrivilegeScopes(targetUser, location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE)));
		assertRefused(() -> userRoleScopeService.getActiveUsersAssignedForScope(location.getId(),
		    Collections.singletonList(targetRole.getRole())));
		assertRefused(() -> userRoleScopeService.getCurrentUserSessionInfo());
		assertRefused(() -> userRoleScopeService.currentUserHasStockManagementPrivilege(location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertRefused(() -> userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertRefused(() -> userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE)));
		assertRefused(() -> userRoleScopeService.getCurrentUserRecordPrivilegeFilters(location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
	}
	
	private UserRoleScope newScope() {
		UserRoleScope newScope = new UserRoleScope();
		newScope.setUser(targetUser);
		newScope.setRole(targetRole);
		newScope.setPermanent(true);
		newScope.setEnabled(true);
		
		UserRoleScopeLocation scopeLocation = new UserRoleScopeLocation();
		scopeLocation.setLocation(location);
		scopeLocation.setEnableDescendants(false);
		newScope.addUserRoleScopeLocation(scopeLocation);
		
		UserRoleScopeOperationType scopeOperationType = new UserRoleScopeOperationType();
		scopeOperationType.setStockOperationType(StockOperationType.RECEIPT);
		newScope.addUserRoleScopeOperationType(scopeOperationType);
		return newScope;
	}
	
	private void assertAllowed(Executable call) {
		assertDoesNotThrow(call);
	}
	
	private void assertRefused(Executable call) {
		assertThrows(APIAuthenticationException.class, call);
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
	
	private void loginWithOnly(String privilegeName) {
		UserService userService = Context.getUserService();
		Privilege privilege = userService.getPrivilege(privilegeName);
		if (privilege == null) {
			privilege = userService.savePrivilege(new Privilege(privilegeName, privilegeName));
		}
		Role role = new Role("Scope privilege test " + UUID.randomUUID().toString().substring(0, 6), "Single privilege");
		role.addPrivilege(privilege);
		userService.saveRole(role);
		
		User user = createUser("priv_tester_" + UUID.randomUUID().toString().substring(0, 6), role);
		Context.flushSession();
		
		Context.logout();
		Context.authenticate(user.getUsername(), PASSWORD);
	}
}

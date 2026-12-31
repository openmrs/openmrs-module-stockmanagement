/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.UUID;

import org.apache.commons.lang.time.DateUtils;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.UserService;
import org.openmrs.api.ValidationException;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.StockManagementException;
import org.openmrs.module.stockmanagement.api.UserRoleScopeService;
import org.openmrs.module.stockmanagement.api.dto.PrivilegeScope;
import org.openmrs.module.stockmanagement.api.dto.RecordPrivilegeFilter;
import org.openmrs.module.stockmanagement.api.dto.SessionInfo;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class UserRoleScopeServiceImplTest extends BaseModuleContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	@Autowired
	private UserRoleScopeService userRoleScopeService;
	
	private Role stockRole;
	
	private User targetUser;
	
	private Location location;
	
	@BeforeEach
	public void setup() {
		UserService userService = Context.getUserService();
		Privilege mutateOps = ensurePrivilege(userService, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE);
		Privilege viewOps = ensurePrivilege(userService, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS);
		Privilege mutateScopes = ensurePrivilege(userService, Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE);
		Privilege customPrivilege = ensurePrivilege(userService, "Stock Custom NonStock Constant Privilege");
		
		stockRole = new Role("Stock Operator Service Test", "Holds stock operations privileges");
		stockRole.addPrivilege(mutateOps);
		stockRole.addPrivilege(viewOps);
		stockRole.addPrivilege(mutateScopes);
		stockRole.addPrivilege(customPrivilege);
		stockRole = userService.saveRole(stockRole);
		
		targetUser = createUser("svc_user_" + UUID.randomUUID().toString().substring(0, 8), stockRole);
		location = new Location();
		location.setName("Service Location " + UUID.randomUUID());
		location = Context.getLocationService().saveLocation(location);
	}
	
	@Test
	public void getByNullIdOrUuid_shouldReturnNull() {
		assertNull(userRoleScopeService.getUserRoleScope(null));
		assertNull(userRoleScopeService.getUserRoleScopeByUuid(null));
	}
	
	@Test
	public void saveUserRoleScope_shouldHandleNullLocationAndOperationTypeSets() {
		UserRoleScope scope = new UserRoleScope();
		scope.setUser(targetUser);
		scope.setRole(stockRole);
		
		UserRoleScope saved = userRoleScopeService.saveUserRoleScope(scope);
		assertNotNull(saved.getId());
		assertFalse(saved.getEnabled());
		assertTrue(saved.getPermanent());
	}
	
	@Test
	public void saveUserRoleScope_shouldPopulateMissingBackReferencesAndUpdateCleanly() {
		UserRoleScope scope = new UserRoleScope();
		scope.setUser(targetUser);
		scope.setRole(stockRole);
		scope.setPermanent(true);
		scope.setEnabled(true);
		UserRoleScopeLocation loc = new UserRoleScopeLocation();
		loc.setLocation(location);
		loc.setEnableDescendants(true);
		scope.setUserRoleScopeLocations(new LinkedHashSet<>(Collections.singletonList(loc)));
		UserRoleScopeOperationType op = new UserRoleScopeOperationType();
		op.setStockOperationType(StockOperationType.RECEIPT);
		scope.setUserRoleScopeOperationTypes(new LinkedHashSet<>(Collections.singletonList(op)));
		
		UserRoleScope saved = userRoleScopeService.saveUserRoleScope(scope);
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScope reloaded = userRoleScopeService.getUserRoleScope(saved.getId());
		assertEquals(saved.getId(), reloaded.getUserRoleScopeLocations().iterator().next().getUserRoleScope().getId());
		assertEquals(saved.getId(), reloaded.getUserRoleScopeOperationTypes().iterator().next().getUserRoleScope().getId());
		
		reloaded.setEnabled(false);
		userRoleScopeService.saveUserRoleScope(reloaded);
		Context.flushSession();
		Context.clearSession();
		
		assertFalse(userRoleScopeService.getUserRoleScope(saved.getId()).getEnabled());
		assertEquals(1,
		    userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().query(targetUser.getUsername()).build())
		            .get(0).getUserRoleScopeLocations().size());
		UserRoleScopeSearch search = UserRoleScopeSearch.builder().query(targetUser.getUsername()).build();
		assertEquals(1L, userRoleScopeService.countUserRoleScopes(search));
		assertEquals(1, userRoleScopeService.getUserRoleScopes(search, 0, 1).size());
		assertTrue(userRoleScopeService.getUserRoleScopes(search, 1, 1).isEmpty());
	}
	
	@Test
	public void voidUserRoleScope_shouldCascadeVoidingToLocationsAndOperationTypes() {
		UserRoleScope scope = buildCompleteScope(targetUser, stockRole, location, StockOperationType.RECEIPT);
		userRoleScopeService.saveUserRoleScope(scope);
		Context.flushSession();
		
		userRoleScopeService.voidUserRoleScope(scope, "Role revoked");
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScope reloaded = userRoleScopeService.getUserRoleScopeByUuid(scope.getUuid());
		assertTrue(reloaded.getVoided());
		assertEquals("Role revoked", reloaded.getVoidReason());
		assertTrue(reloaded.getUserRoleScopeLocations().iterator().next().getVoided());
		assertTrue(reloaded.getUserRoleScopeOperationTypes().iterator().next().getVoided());
		assertTrue(userRoleScopeService
		        .getUserRoleScopes(UserRoleScopeSearch.builder().query(targetUser.getUsername()).build()).isEmpty());
		Context.authenticate(targetUser.getUsername(), PASSWORD);
		assertFalse(userRoleScopeService.currentUserHasStockManagementPrivilege(location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
	}
	
	@Test
	public void voidUserRoleScope_shouldRejectAReasonThatIsTooLong() {
		UserRoleScope scope = buildCompleteScope(targetUser, stockRole, location, StockOperationType.RECEIPT);
		userRoleScopeService.saveUserRoleScope(scope);
		
		assertThrows(ValidationException.class,
		    () -> userRoleScopeService.voidUserRoleScope(scope, StringUtils.repeat("a", 256)));
	}
	
	@Test
	public void voidUserRoleScope_shouldVoidAScopeWhoseDatesAreReversed() {
		UserRoleScope scope = buildCompleteScope(targetUser, stockRole, location, StockOperationType.RECEIPT);
		userRoleScopeService.saveUserRoleScope(scope);
		// an older version could store dates that a save now refuses
		scope.setPermanent(false);
		scope.setActiveFrom(DateUtils.addDays(new Date(), 1));
		scope.setActiveTo(new Date());
		
		userRoleScopeService.voidUserRoleScope(scope, "No longer needed");
		
		assertTrue(scope.getVoided());
	}
	
	@Test
	public void saveUserRoleScope_shouldRejectCreatingOrUpdatingOwnScope() {
		UserRoleScope existing = buildCompleteScope(targetUser, stockRole, location, StockOperationType.RECEIPT);
		userRoleScopeService.saveUserRoleScope(existing);
		Context.flushSession();
		
		Context.authenticate(targetUser.getUsername(), PASSWORD);
		UserRoleScope ownNew = buildCompleteScope(targetUser, stockRole, location, StockOperationType.ADJUSTMENT);
		StockManagementException createException = assertThrows(StockManagementException.class,
		    () -> userRoleScopeService.saveUserRoleScope(ownNew));
		assertEquals(Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.useruuid.selfupdate"),
		    createException.getMessage());
		
		existing.setEnabled(false);
		assertThrows(StockManagementException.class, () -> userRoleScopeService.saveUserRoleScope(existing));
		
		// deleting it is still allowed
		userRoleScopeService.voidUserRoleScope(existing, "No longer needed");
		assertTrue(existing.getVoided());
	}
	
	@Test
	public void privilegeLookups_shouldFilterToKnownPrivilegesWhenRequestedAndReturnAllOnSessionInfo() {
		userRoleScopeService
		        .saveUserRoleScope(buildCompleteScope(targetUser, stockRole, location, StockOperationType.RECEIPT));
		Context.flushSession();
		
		// Current authenticated user (admin) has no scopes assigned
		assertFalse(userRoleScopeService.currentUserHasStockManagementPrivilege(location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertTrue(userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT, null).isEmpty());
		
		Context.authenticate(targetUser.getUsername(), PASSWORD);
		assertTrue(userRoleScopeService.currentUserHasStockManagementPrivilege(location, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertEquals(1, userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Collections.singletonList(Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE)).size());
		
		// non-stock privileges are ignored when explicit privilege filtering is requested
		assertTrue(userRoleScopeService.getCurrentUserPrivilegeScopes(location, StockOperationType.RECEIPT,
		    Collections.singletonList("Stock Custom NonStock Constant Privilege")).isEmpty());
		
		HashSet<PrivilegeScope> filtered = userRoleScopeService.getCurrentUserPrivilegeScopes(location,
		    StockOperationType.RECEIPT, Arrays.asList(Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE,
		        "Stock Custom NonStock Constant Privilege"));
		assertEquals(1, filtered.size());
		assertEquals(Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE, filtered.iterator().next().getPrivilege());
		
		SessionInfo session = userRoleScopeService.getCurrentUserSessionInfo();
		assertTrue(session.getPrivileges().stream()
		        .anyMatch(p -> "Stock Custom NonStock Constant Privilege".equals(p.getPrivilege())));
		HashSet<RecordPrivilegeFilter> recordFilters = userRoleScopeService.getCurrentUserRecordPrivilegeFilters(null, null,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS);
		assertEquals(1, recordFilters.size());
		RecordPrivilegeFilter recordFilter = recordFilters.iterator().next();
		assertEquals(location.getId(), recordFilter.getLocationId());
		assertEquals(StockOperationType.RECEIPT, recordFilter.getOperationType());
	}
	
	private UserRoleScope buildCompleteScope(User user, Role role, Location loc, StockOperationType opType) {
		UserRoleScope scope = new UserRoleScope();
		scope.setUser(user);
		scope.setRole(role);
		scope.setPermanent(true);
		scope.setEnabled(true);
		UserRoleScopeLocation scopeLocation = new UserRoleScopeLocation();
		scopeLocation.setUserRoleScope(scope);
		scopeLocation.setLocation(loc);
		scopeLocation.setEnableDescendants(false);
		scope.setUserRoleScopeLocations(new LinkedHashSet<>(Collections.singletonList(scopeLocation)));
		UserRoleScopeOperationType scopeOp = new UserRoleScopeOperationType();
		scopeOp.setUserRoleScope(scope);
		scopeOp.setStockOperationType(opType);
		scope.setUserRoleScopeOperationTypes(new LinkedHashSet<>(Collections.singletonList(scopeOp)));
		return scope;
	}
	
	private Privilege ensurePrivilege(UserService userService, String privilegeName) {
		Privilege privilege = userService.getPrivilege(privilegeName);
		if (privilege == null) {
			privilege = userService.savePrivilege(new Privilege(privilegeName, privilegeName));
		}
		return privilege;
	}
	
	private User createUser(String username, Role role) {
		Person person = new Person();
		person.setGender("M");
		person.addName(new PersonName("Service", null, "Tester"));
		person = Context.getPersonService().savePerson(person);
		
		User user = new User();
		user.setPerson(person);
		user.setUsername(username);
		user.addRole(role);
		return Context.getUserService().createUser(user, PASSWORD);
	}
}

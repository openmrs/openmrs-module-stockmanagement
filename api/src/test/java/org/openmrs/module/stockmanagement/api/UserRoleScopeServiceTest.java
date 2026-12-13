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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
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
import org.openmrs.api.LocationService;
import org.openmrs.api.UserService;
import org.openmrs.api.ValidationException;
import org.openmrs.api.context.Context;
import org.openmrs.util.PrivilegeConstants;
import org.openmrs.module.stockmanagement.EntityUtil;
import org.openmrs.module.stockmanagement.api.dto.PrivilegeScope;
import org.openmrs.module.stockmanagement.api.dto.RecordPrivilegeFilter;
import org.openmrs.module.stockmanagement.api.dto.SessionInfo;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.openmrs.util.OpenmrsUtil;
import org.openmrs.util.PrivilegeConstants;
import org.springframework.beans.factory.annotation.Autowired;

public class UserRoleScopeServiceTest extends BaseModuleContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	@Autowired
	private UserRoleScopeService userRoleScopeService;
	
	@Autowired
	private StockManagementService stockManagementService;
	
	private Location parentLocation;
	
	private Location childLocation;
	
	private Location grandchildLocation;
	
	private Party grandchildParty;
	
	private Role managerRole;
	
	private User clerkUser;
	
	@BeforeEach
	public void setUp() throws Exception {
		initializeInMemoryDatabase();
		executeDataSet(EntityUtil.STOCK_MANAGEMENT_DATA_SET);
		
		LocationService locationService = Context.getLocationService();
		parentLocation = saveNewLocation(null);
		childLocation = saveNewLocation(parentLocation);
		grandchildLocation = saveNewLocation(childLocation);
		
		stockManagementService.getOrCreatePartyByLocation(parentLocation);
		stockManagementService.getOrCreatePartyByLocation(childLocation);
		grandchildParty = stockManagementService.getOrCreatePartyByLocation(grandchildLocation);
		Context.flushSession();
		Context.clearSession();
		
		managerRole = createRoleWithPrivileges("Scope Manager " + UUID.randomUUID().toString().substring(0, 6),
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS, Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
		    Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_APPROVE,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_RECEIVEITEMS, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE,
		    Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE, PrivilegeConstants.GET_LOCATIONS,
		    PrivilegeConstants.GET_USERS);
		clerkUser = createTestUser("scope_clerk_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
	}
	
	@Test
	public void contextGetService_shouldResolveUserRoleScopeService() {
		assertSame(userRoleScopeService, Context.getService(UserRoleScopeService.class));
		assertNull(userRoleScopeService.getUserRoleScope(null));
		assertNull(userRoleScopeService.getUserRoleScopeByUuid(null));
		assertNull(userRoleScopeService.getUserRoleScopeByUuid(" "));
	}
	
	@Test
	public void saveAndVoidUserRoleScope_shouldPersistUpdateAndExcludeVoidedScopes() {
		UserRoleScope saved = grantScope(clerkUser, managerRole, parentLocation, true, StockOperationType.RECEIPT);
		assertNotNull(saved.getId());
		
		UserRoleScope loaded = userRoleScopeService.getUserRoleScope(saved.getId());
		assertEquals(saved.getUuid(), loaded.getUuid());
		assertEquals(clerkUser, loaded.getUser());
		assertEquals(managerRole, loaded.getRole());
		
		assertTrue(userRoleScopeService.userHasStockManagementPrivilege(clerkUser, grandchildLocation,
		    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		
		UserRoleScope voided = userRoleScopeService.voidUserRoleScope(loaded, "Role rotated");
		Context.flushSession();
		Context.clearSession();
		
		assertTrue(voided.getVoided());
		assertEquals("Role rotated", voided.getVoidReason());
		assertNotNull(voided.getVoidedBy());
		assertNotNull(voided.getDateVoided());
		UserRoleScope reloadedVoided = userRoleScopeService.getUserRoleScope(saved.getId());
		assertTrue(reloadedVoided.getVoided());
		assertTrue(reloadedVoided.getUserRoleScopeLocations().stream()
		        .allMatch(l -> Boolean.TRUE.equals(l.getVoided()) && l.getVoidedBy() != null && l.getDateVoided() != null));
		assertTrue(reloadedVoided.getUserRoleScopeOperationTypes().stream()
		        .allMatch(o -> Boolean.TRUE.equals(o.getVoided()) && o.getVoidedBy() != null && o.getDateVoided() != null));
		assertFalse(userRoleScopeService.userHasStockManagementPrivilege(clerkUser, grandchildLocation,
		    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertFalse(userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().user(clerkUser).build()).stream()
		        .anyMatch(s -> s.getUuid().equals(saved.getUuid())));
		assertTrue(
		    userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().user(clerkUser).includeVoided(true).build())
		            .stream().anyMatch(s -> s.getUuid().equals(saved.getUuid())));
	}
	
	@Test
	public void voidUserRoleScope_shouldRejectAReasonThatIsTooLong() {
		UserRoleScope scope = grantScope(clerkUser, managerRole, parentLocation, false, StockOperationType.RECEIPT);
		
		assertThrows(ValidationException.class,
		    () -> userRoleScopeService.voidUserRoleScope(scope, StringUtils.repeat("a", 256)));
	}
	
	@Test
	public void saveUserRoleScope_shouldNotLetAUserGrantOrWidenTheirOwnScope() {
		UserRoleScope own = grantScope(clerkUser, managerRole, grandchildLocation, false, StockOperationType.ADJUSTMENT);
		Context.authenticate(clerkUser.getUsername(), PASSWORD);
		String expectedMessage = Context.getMessageSourceService()
		        .getMessage("stockmanagement.userrolescopes.useruuid.selfupdate");
		
		StockManagementException createEx = assertThrows(StockManagementException.class,
		    () -> grantScope(clerkUser, managerRole, parentLocation, true, StockOperationType.ADJUSTMENT));
		assertEquals(expectedMessage, createEx.getMessage());
		
		StockManagementException updateEx = assertThrows(StockManagementException.class,
		    () -> rescope(own, parentLocation, true, StockOperationType.ADJUSTMENT));
		assertEquals(expectedMessage, updateEx.getMessage());
		
		Context.flushSession();
		Context.clearSession();
		assertFalse(userRoleScopeService.userHasStockManagementPrivilege(clerkUser, parentLocation,
		    StockOperationType.ADJUSTMENT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
	}
	
	@Test
	public void getUserRoleScopes_shouldSupportSearchFilteringCountAndPagination() {
		User other = createTestUser("search_other_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		UserRoleScope first = grantScope(clerkUser, managerRole, parentLocation, true, StockOperationType.RECEIPT);
		UserRoleScope second = grantScope(other, managerRole, childLocation, false, StockOperationType.ADJUSTMENT);
		Context.flushSession();
		
		assertEquals(2L, userRoleScopeService.getUserRoleScopeCount(UserRoleScopeSearch.builder().build()));
		assertEquals(1, userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build(), 0, 1).size());
		assertEquals(Collections.singletonList(second.getUuid()),
		    userRoleScopeService
		            .getUserRoleScopes(UserRoleScopeSearch.builder().location(childLocation)
		                    .operationType(StockOperationType.ADJUSTMENT).build())
		            .stream().map(UserRoleScope::getUuid).collect(java.util.stream.Collectors.toList()));
		assertEquals(Collections.singletonList(first.getUuid()),
		    userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().query(clerkUser.getUsername()).build())
		            .stream().map(UserRoleScope::getUuid).collect(java.util.stream.Collectors.toList()));
	}
	
	@Test
	public void userHasStockManagementPrivilege_shouldRespectActiveDatesAndEnabledFlag() {
		User user = createTestUser("dates_user_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		Date today = new Date();
		
		// Disabled permanent scope grants nothing
		saveDateBoundedScope(user, managerRole, parentLocation, false, StockOperationType.RECEIPT, false, true, null, null);
		assertFalse(userRoleScopeService.userHasStockManagementPrivilege(user, parentLocation, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		
		// Expired scope grants nothing
		saveDateBoundedScope(user, managerRole, childLocation, false, StockOperationType.RECEIPT, true, false,
		    DateUtils.addDays(today, -10), DateUtils.addDays(today, -2));
		assertFalse(userRoleScopeService.userHasStockManagementPrivilege(user, childLocation, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		
		// Future scope grants nothing
		saveDateBoundedScope(user, managerRole, grandchildLocation, false, StockOperationType.RECEIPT, true, false,
		    DateUtils.addDays(today, 2), DateUtils.addDays(today, 10));
		assertFalse(userRoleScopeService.userHasStockManagementPrivilege(user, grandchildLocation,
		    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		
		// Active window covering today grants access
		saveDateBoundedScope(user, managerRole, childLocation, false, StockOperationType.STOCK_ISSUE, true, false,
		    DateUtils.addDays(today, -1), DateUtils.addDays(today, 1));
		assertTrue(userRoleScopeService.userHasStockManagementPrivilege(user, childLocation, StockOperationType.STOCK_ISSUE,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertFalse(userRoleScopeService.userHasStockManagementPrivilege(null, childLocation, StockOperationType.STOCK_ISSUE,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
	}
	
	@Test
	public void userHasStockManagementPrivilege_shouldAllowExactDateBoundariesAndRejectIncompleteDateBounds() {
		User descendantUser = createTestUser("perm_desc_b_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		User directUser = createTestUser("perm_dir_b_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		UserRoleScope descendantScope = grantScope(descendantUser, managerRole, parentLocation, true,
		    StockOperationType.RECEIPT);
		UserRoleScope directScope = grantScope(directUser, managerRole, childLocation, false, StockOperationType.RECEIPT);
		List<String> roles = Collections.singletonList(managerRole.getRole());
		Date today = OpenmrsUtil.firstSecondOfDay(new Date());
		
		Date[][] validWindows = new Date[][] { { today, today }, { today, DateUtils.addDays(today, 5) },
		        { DateUtils.addDays(today, -5), today } };
		for (Date[] window : validWindows) {
			for (UserRoleScope scope : Arrays.asList(descendantScope, directScope)) {
				scope.setPermanent(false);
				scope.setActiveFrom(window[0]);
				scope.setActiveTo(window[1]);
				userRoleScopeService.saveUserRoleScope(scope);
			}
			Context.flushSession();
			assertTrue(userRoleScopeService.userHasStockManagementPrivilege(descendantUser, parentLocation,
			    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
			assertTrue(userRoleScopeService.userHasStockManagementPrivilege(descendantUser, childLocation,
			    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
			assertTrue(userRoleScopeService.getActiveUsersAssignedForScope(parentLocation.getId(), roles)
			        .contains(descendantUser.getId()));
			assertTrue(userRoleScopeService.getActiveUsersAssignedForScope(childLocation.getId(), roles)
			        .contains(descendantUser.getId()));
			assertTrue(userRoleScopeService.userHasStockManagementPrivilege(directUser, childLocation,
			    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
			assertTrue(userRoleScopeService.getActiveUsersAssignedForScope(childLocation.getId(), roles)
			        .contains(directUser.getId()));
		}
		
		Date[][] invalidWindows = new Date[][] { { today, null }, { null, today },
		        { DateUtils.addDays(today, 1), DateUtils.addDays(today, -1) } };
		for (Date[] window : invalidWindows) {
			for (UserRoleScope scope : Arrays.asList(descendantScope, directScope)) {
				scope.setPermanent(false);
				scope.setActiveFrom(window[0]);
				scope.setActiveTo(window[1]);
			}
			Context.flushSession();
			assertFalse(userRoleScopeService.userHasStockManagementPrivilege(descendantUser, childLocation,
			    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
			assertFalse(userRoleScopeService.getActiveUsersAssignedForScope(childLocation.getId(), roles)
			        .contains(descendantUser.getId()));
		}
		assertTrue(
		    userRoleScopeService.getActiveUsersAssignedForScope(parentLocation.getId(), Collections.emptyList()).isEmpty());
	}
	
	@Test
	public void userHasStockManagementPrivilege_shouldDenyPermissionWhenLocationOrOperationTypeRemovedFromScope() {
		User user = createTestUser("perm_less_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		UserRoleScope inherited = grantScope(user, managerRole, parentLocation, true, StockOperationType.RECEIPT);
		UserRoleScope direct = grantScope(user, managerRole, childLocation, false, StockOperationType.RECEIPT);
		rescope(inherited, grandchildLocation, false, StockOperationType.RECEIPT);
		rescope(direct, grandchildLocation, false, StockOperationType.RECEIPT);
		
		assertTrue(userRoleScopeService.userHasStockManagementPrivilege(user, grandchildLocation, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertFalse(userRoleScopeService.userHasStockManagementPrivilege(user, childLocation, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertFalse(userRoleScopeService
		        .getActiveUsersAssignedForScope(childLocation.getId(), Collections.singletonList(managerRole.getRole()))
		        .contains(user.getId()));
		
		rescope(direct, childLocation, false, StockOperationType.STOCK_ISSUE);
		assertTrue(userRoleScopeService.userHasStockManagementPrivilege(user, childLocation, StockOperationType.STOCK_ISSUE,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertFalse(userRoleScopeService.userHasStockManagementPrivilege(user, childLocation, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
	}
	
	@Test
	public void userHasStockManagementPrivilege_shouldEnforceUserLocationOperationTypeAndWildcardMatches() {
		User user = createTestUser("perm_scope_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		User other = createTestUser("perm_other_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		grantScope(user, managerRole, childLocation, true, StockOperationType.RECEIPT);
		grantScope(other, managerRole, parentLocation, false, StockOperationType.DISPOSED);
		
		// Wildcard location/operation type matches active scope; wrong op type or another user's scope fails
		assertTrue(userRoleScopeService.userHasStockManagementPrivilege(user, null, null,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertTrue(userRoleScopeService.userHasStockManagementPrivilege(user, grandchildLocation, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertFalse(userRoleScopeService.userHasStockManagementPrivilege(user, parentLocation, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertFalse(userRoleScopeService.userHasStockManagementPrivilege(user, childLocation, StockOperationType.STOCK_ISSUE,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertFalse(userRoleScopeService.userHasStockManagementPrivilege(user, parentLocation, StockOperationType.DISPOSED,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
	}
	
	@Test
	public void userHasStockManagementPrivilege_shouldGrantPermissionAtRetiredLocationsAndLocationsWithoutParty() {
		Location noPartyLocation = saveNewLocation(childLocation);
		User inheriting = createTestUser("perm_noparty_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		grantScope(inheriting, managerRole, parentLocation, true, StockOperationType.RECEIPT);
		User direct = createTestUser("perm_ret_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		grantScope(direct, managerRole, noPartyLocation, false, StockOperationType.RECEIPT);
		
		assertNull(stockManagementService.getPartyByLocation(noPartyLocation));
		assertTrue(userRoleScopeService.userHasStockManagementPrivilege(inheriting, noPartyLocation,
		    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertTrue(userRoleScopeService.userHasStockManagementPrivilege(direct, noPartyLocation, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		
		retire(noPartyLocation);
		assertTrue(userRoleScopeService.userHasStockManagementPrivilege(inheriting, noPartyLocation,
		    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertTrue(userRoleScopeService.userHasStockManagementPrivilege(direct, noPartyLocation, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
	}
	
	@Test
	public void userHasStockManagementPrivilege_shouldFollowTheRolesTheScopedRoleInherits() {
		Role inheriting = createRoleWithPrivileges("Inheriting Role " + UUID.randomUUID().toString().substring(0, 6),
		    Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES);
		inheriting.setInheritedRoles(new HashSet<>(Collections.singleton(managerRole)));
		Context.getUserService().saveRole(inheriting);
		
		User scopedOnOwnRole = createTestUser("perm_own_" + UUID.randomUUID().toString().substring(0, 6), inheriting);
		grantScope(scopedOnOwnRole, inheriting, childLocation, false, StockOperationType.RECEIPT);
		User scopedOnInheritedRole = createTestUser("perm_parent_" + UUID.randomUUID().toString().substring(0, 6),
		    inheriting);
		grantScope(scopedOnInheritedRole, managerRole, childLocation, false, StockOperationType.RECEIPT);
		
		assertTrue(userRoleScopeService.userHasStockManagementPrivilege(scopedOnOwnRole, childLocation,
		    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertTrue(userRoleScopeService.userHasStockManagementPrivilege(scopedOnInheritedRole, childLocation,
		    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
	}
	
	@Test
	public void getPrivilegeScopesAndCurrentUserFilters_shouldFlattenAcrossHierarchyAndRespectPrivilegeFilters() {
		User user = createTestUser("flatten_user_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		grantScope(user, managerRole, parentLocation, true, StockOperationType.RECEIPT);
		
		HashSet<PrivilegeScope> childScopes = userRoleScopeService.getPrivilegeScopes(user, childLocation,
		    StockOperationType.RECEIPT, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE);
		assertFalse(childScopes.isEmpty());
		assertTrue(childScopes.stream().anyMatch(s -> childLocation.getUuid().equals(s.getLocationUuid())));
		
		// Explicit privilege filters remain restricted to Privileges.ALL (never GET_LOCATIONS etc.)
		HashSet<PrivilegeScope> explicitFilteredScopes = userRoleScopeService.getPrivilegeScopes(user, null, null,
		    Arrays.asList(PrivilegeConstants.GET_LOCATIONS, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertFalse(explicitFilteredScopes.isEmpty());
		assertTrue(explicitFilteredScopes.stream()
		        .allMatch(s -> Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS.equals(s.getPrivilege())));
		assertTrue(explicitFilteredScopes.stream().allMatch(s -> s.getRole() == null));
		
		// Null filters return flattened scopes across descendants for session info
		HashSet<PrivilegeScope> allScopes = userRoleScopeService.getPrivilegeScopes(user, null, null, (List<String>) null);
		assertTrue(allScopes.stream().allMatch(s -> s.getRole() == null));
		assertTrue(allScopes.stream()
		        .anyMatch(s -> parentLocation.getUuid().equals(s.getLocationUuid())
		                && StockOperationType.RECEIPT == s.getStockOperationType()
		                && Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE.equals(s.getPrivilege())));
		assertTrue(allScopes.stream().anyMatch(s -> childLocation.getUuid().equals(s.getLocationUuid())
		        && Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS.equals(s.getPrivilege())));
		assertTrue(allScopes.stream().anyMatch(s -> grandchildLocation.getUuid().equals(s.getLocationUuid())
		        && grandchildParty.getUuid().equals(s.getPartyUuid())
		        && Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_APPROVE.equals(s.getPrivilege()) && s.getIsPermanent()));
		assertFalse(allScopes.stream().anyMatch(s -> StockOperationType.STOCK_ISSUE == s.getStockOperationType()));
		
		Context.authenticate(user.getUsername(), PASSWORD);
		
		SessionInfo sessionInfo = userRoleScopeService.getCurrentUserSessionInfo();
		assertNotNull(sessionInfo.getPrivileges());
		assertEquals(allScopes, sessionInfo.getPrivileges());
		assertTrue(userRoleScopeService.currentUserHasStockManagementPrivilege(childLocation, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertFalse(userRoleScopeService.currentUserHasStockManagementPrivilege(childLocation, StockOperationType.RECEIPT,
		    Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE));
		
		HashSet<PrivilegeScope> currentUserExplicitScopes = userRoleScopeService.getCurrentUserPrivilegeScopes(null, null,
		    Arrays.asList(PrivilegeConstants.GET_LOCATIONS, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS));
		assertEquals(explicitFilteredScopes, currentUserExplicitScopes);
		
		HashSet<RecordPrivilegeFilter> filters = userRoleScopeService.getCurrentUserRecordPrivilegeFilters(null, null,
		    Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS);
		assertEquals(3, filters.size());
		assertTrue(filters.stream().anyMatch(f -> f.getLocationId().equals(grandchildLocation.getId())
		        && f.getOperationType() == StockOperationType.RECEIPT));
		assertTrue(userRoleScopeService
		        .getCurrentUserRecordPrivilegeFilters(null, null, Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE).isEmpty());
	}
	
	@Test
	public void getActiveUsersAssignedForScope_shouldRespectHierarchyRolesVoidingAndRetirement() {
		User inherited = createTestUser("active_desc_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		UserRoleScope inheritedScope = grantScope(inherited, managerRole, parentLocation, true, StockOperationType.RECEIPT);
		User nonInherited = createTestUser("active_nodesc_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		grantScope(nonInherited, managerRole, parentLocation, false, StockOperationType.RECEIPT);
		User directChild = createTestUser("active_child_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		UserRoleScope directScope = grantScope(directChild, managerRole, childLocation, true, StockOperationType.RECEIPT);
		
		List<String> roles = Collections.singletonList(managerRole.getRole());
		assertTrue(userRoleScopeService.getActiveUsersAssignedForScope(parentLocation.getId(), roles)
		        .containsAll(Arrays.asList(inherited.getId(), nonInherited.getId())));
		assertFalse(userRoleScopeService.getActiveUsersAssignedForScope(parentLocation.getId(), roles)
		        .contains(directChild.getId()));
		
		List<Integer> childUsers = userRoleScopeService.getActiveUsersAssignedForScope(childLocation.getId(), roles);
		assertTrue(childUsers.containsAll(Arrays.asList(inherited.getId(), directChild.getId())));
		assertFalse(childUsers.contains(nonInherited.getId()));
		
		assertFalse(userRoleScopeService
		        .getActiveUsersAssignedForScope(childLocation.getId(), Collections.singletonList("MissingRole"))
		        .contains(inherited.getId()));
		
		userRoleScopeService.voidUserRoleScope(inheritedScope, "Voided");
		Context.getUserService().retireUser(directChild, "Retired");
		Context.flushSession();
		Context.clearSession();
		List<Integer> afterVoidAndRetire = userRoleScopeService.getActiveUsersAssignedForScope(childLocation.getId(), roles);
		assertFalse(afterVoidAndRetire.contains(inherited.getId()));
		assertFalse(afterVoidAndRetire.contains(directChild.getId()));
		
		// Re-grant on child location and verify location retirement excludes users there
		User activeChild = createTestUser("active_loc_ret_" + UUID.randomUUID().toString().substring(0, 6), managerRole);
		grantScope(activeChild, managerRole, childLocation, false, StockOperationType.RECEIPT);
		assertTrue(
		    userRoleScopeService.getActiveUsersAssignedForScope(childLocation.getId(), roles).contains(activeChild.getId()));
		retire(childLocation);
		assertFalse(
		    userRoleScopeService.getActiveUsersAssignedForScope(childLocation.getId(), roles).contains(activeChild.getId()));
		assertTrue(userRoleScopeService.getActiveUsersAssignedForScope(null, roles).isEmpty());
		assertTrue(userRoleScopeService.getActiveUsersAssignedForScope(childLocation.getId(), null).isEmpty());
		assertTrue(
		    userRoleScopeService.getActiveUsersAssignedForScope(childLocation.getId(), Collections.emptyList()).isEmpty());
		assertNotNull(directScope);
	}
	
	private Location saveNewLocation(Location parent) {
		Location location = new Location();
		location.setName("Scope Location " + UUID.randomUUID());
		location.setParentLocation(parent);
		return Context.getLocationService().saveLocation(location);
	}
	
	private void retire(Location location) {
		Location managedLocation = Context.getLocationService().getLocation(location.getId());
		Context.getLocationService().retireLocation(managedLocation, "Retiring in test");
		Context.flushSession();
		Context.clearSession();
	}
	
	private Role createRoleWithPrivileges(String roleName, String... privilegeNames) {
		UserService userService = Context.getUserService();
		Role role = new Role();
		role.setRole(roleName);
		role.setDescription("Test role " + roleName);
		for (String privName : privilegeNames) {
			Privilege privilege = userService.getPrivilege(privName);
			if (privilege == null) {
				privilege = userService.savePrivilege(new Privilege(privName, privName));
			}
			role.addPrivilege(privilege);
		}
		return userService.saveRole(role);
	}
	
	private User createTestUser(String username, Role role) {
		Person person = new Person();
		person.setGender("M");
		person.addName(new PersonName("Test", null, username));
		person = Context.getPersonService().savePerson(person);
		
		User user = new User(person);
		user.setUsername(username);
		user.addRole(role);
		return Context.getUserService().createUser(user, PASSWORD);
	}
	
	private UserRoleScope grantScope(User user, Role role, Location location, boolean enableDescendants,
	        StockOperationType operationType) {
		return saveDateBoundedScope(user, role, location, enableDescendants, operationType, true, true, null, null);
	}
	
	private UserRoleScope saveDateBoundedScope(User user, Role role, Location location, boolean enableDescendants,
	        StockOperationType operationType, boolean enabled, boolean permanent, Date activeFrom, Date activeTo) {
		UserRoleScope scope = new UserRoleScope();
		scope.setUser(user);
		scope.setRole(role);
		scope.setEnabled(enabled);
		scope.setPermanent(permanent);
		scope.setActiveFrom(activeFrom);
		scope.setActiveTo(activeTo);
		
		UserRoleScopeLocation scopeLocation = new UserRoleScopeLocation();
		scopeLocation.setLocation(location);
		scopeLocation.setEnableDescendants(enableDescendants);
		scope.addUserRoleScopeLocation(scopeLocation);
		
		UserRoleScopeOperationType scopeOperationType = new UserRoleScopeOperationType();
		scopeOperationType.setStockOperationType(operationType);
		scope.addUserRoleScopeOperationType(scopeOperationType);
		
		return userRoleScopeService.saveUserRoleScope(scope);
	}
	
	private void rescope(UserRoleScope scope, Location newLocation, boolean enableDescendants,
	        StockOperationType newOperationType) {
		UserRoleScope managed = userRoleScopeService.getUserRoleScopeByUuid(scope.getUuid());
		Context.flushSession();
		Context.clearSession();
		
		if (managed.getUserRoleScopeLocations() != null) {
			managed.getUserRoleScopeLocations().stream().filter(l -> !Boolean.TRUE.equals(l.getVoided()))
			        .forEach(l -> l.setVoided(true));
		}
		UserRoleScopeLocation scopeLocation = new UserRoleScopeLocation();
		scopeLocation.setLocation(newLocation);
		scopeLocation.setEnableDescendants(enableDescendants);
		managed.addUserRoleScopeLocation(scopeLocation);
		
		if (managed.getUserRoleScopeOperationTypes() != null) {
			managed.getUserRoleScopeOperationTypes().stream().filter(o -> !Boolean.TRUE.equals(o.getVoided()))
			        .forEach(o -> o.setVoided(true));
		}
		UserRoleScopeOperationType scopeOperationType = new UserRoleScopeOperationType();
		scopeOperationType.setStockOperationType(newOperationType);
		managed.addUserRoleScopeOperationType(scopeOperationType);
		
		userRoleScopeService.saveUserRoleScope(managed);
		Context.flushSession();
	}
}

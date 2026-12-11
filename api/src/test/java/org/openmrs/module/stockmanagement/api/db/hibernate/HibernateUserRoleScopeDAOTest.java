/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.db.hibernate;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.commons.lang.time.DateUtils;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.LocationService;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.db.UserRoleScopeDAO;
import org.openmrs.module.stockmanagement.api.dto.PrivilegeScope;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.openmrs.util.OpenmrsUtil;
import org.springframework.beans.factory.annotation.Autowired;

public class HibernateUserRoleScopeDAOTest extends BaseModuleContextSensitiveTest {
	
	@Autowired
	private UserRoleScopeDAO dao;
	
	@Autowired
	private SessionFactory sessionFactory;
	
	private Role providerRole;
	
	private Role secondRole;
	
	private User aliceUser;
	
	private User bobUser;
	
	private Location parentLocation;
	
	private Location childLocation;
	
	@BeforeEach
	public void setup() {
		UserService userService = Context.getUserService();
		providerRole = userService.getRole("Provider");
		secondRole = new Role("Stock Viewer", "Read scopes");
		userService.saveRole(secondRole);
		
		aliceUser = createUser("alice_store", "Alice", "Middle", "Kowalski", providerRole);
		PersonName extraName = new PersonName("Ally", null, "Alternate");
		aliceUser.getPerson().addName(extraName);
		Context.getPersonService().savePerson(aliceUser.getPerson());
		bobUser = createUser("bob_clerk", "Bob", null, "Smith", secondRole);
		
		LocationService locationService = Context.getLocationService();
		parentLocation = new Location();
		parentLocation.setName("Main Store " + UUID.randomUUID());
		parentLocation = locationService.saveLocation(parentLocation);
		
		childLocation = new Location();
		childLocation.setName("Sub Clinic " + UUID.randomUUID());
		childLocation.setParentLocation(parentLocation);
		childLocation = locationService.saveLocation(childLocation);
	}
	
	@Test
	public void saveUserRoleScope_shouldSaveAllPropertiesAndEnumOperationTypes() {
		Date from = OpenmrsUtil.firstSecondOfDay(new Date());
		Date to = DateUtils.addDays(from, 7);
		UserRoleScope scope = buildScope(aliceUser, providerRole, parentLocation, true, StockOperationType.STOCK_ISSUE, true,
		    false, false);
		scope.setActiveFrom(from);
		scope.setActiveTo(to);
		scope.setChangedBy(Context.getAuthenticatedUser());
		scope.setDateChanged(new Date());
		
		dao.saveUserRoleScope(scope);
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScope saved = dao.getUserRoleScopeByUuid(scope.getUuid());
		assertNotNull(saved);
		assertEquals(saved.getId(), dao.getUserRoleScope(saved.getId()).getId());
		assertThat(saved, hasProperty("uuid", is(scope.getUuid())));
		assertThat(saved, hasProperty("creator", is(scope.getCreator())));
		assertThat(saved, hasProperty("user", is(aliceUser)));
		assertThat(saved, hasProperty("role", is(providerRole)));
		assertThat(saved, hasProperty("permanent", is(false)));
		assertThat(saved, hasProperty("enabled", is(true)));
		assertThat(saved, hasProperty("voided", is(false)));
		assertEquals(1, saved.getUserRoleScopeLocations().size());
		UserRoleScopeLocation savedLocation = saved.getUserRoleScopeLocations().iterator().next();
		assertEquals(parentLocation, savedLocation.getLocation());
		assertTrue(savedLocation.getEnableDescendants());
		
		assertEquals(1, saved.getUserRoleScopeOperationTypes().size());
		UserRoleScopeOperationType savedOp = saved.getUserRoleScopeOperationTypes().iterator().next();
		assertEquals(StockOperationType.STOCK_ISSUE, savedOp.getStockOperationType());
		
		Object storedEnum = sessionFactory.getCurrentSession()
		        .createNativeQuery("select operation_type from stockmgmt_user_role_scope_operation_type where uuid = :uuid")
		        .setParameter("uuid", savedOp.getUuid()).uniqueResult();
		assertEquals("STOCK_ISSUE", storedEnum);
	}
	
	@Test
	public void getUserRoleScopes_shouldMatchQueryTokensAcrossUsernameAndPersonNamesWithoutDuplicates() {
		UserRoleScope multi = new UserRoleScope();
		multi.setUser(aliceUser);
		multi.setRole(providerRole);
		multi.setPermanent(true);
		multi.setEnabled(true);
		UserRoleScopeLocation loc1 = new UserRoleScopeLocation();
		loc1.setUserRoleScope(multi);
		loc1.setLocation(parentLocation);
		loc1.setEnableDescendants(true);
		UserRoleScopeLocation loc2 = new UserRoleScopeLocation();
		loc2.setUserRoleScope(multi);
		loc2.setLocation(childLocation);
		multi.setUserRoleScopeLocations(new LinkedHashSet<>(Arrays.asList(loc1, loc2)));
		UserRoleScopeOperationType op1 = new UserRoleScopeOperationType();
		op1.setUserRoleScope(multi);
		op1.setStockOperationType(StockOperationType.RECEIPT);
		UserRoleScopeOperationType op2 = new UserRoleScopeOperationType();
		op2.setUserRoleScope(multi);
		op2.setStockOperationType(StockOperationType.ADJUSTMENT);
		multi.setUserRoleScopeOperationTypes(new LinkedHashSet<>(Arrays.asList(op1, op2)));
		dao.saveUserRoleScope(multi);
		
		UserRoleScope bobScope = dao.saveUserRoleScope(
		    buildScope(bobUser, secondRole, childLocation, false, StockOperationType.ADJUSTMENT, true, true, false));
		Context.flushSession();
		
		assertEquals(Collections.singletonList(multi.getUuid()), uuidsFor(UserRoleScopeSearch.builder().query("ali")));
		assertEquals(Collections.singletonList(multi.getUuid()), uuidsFor(UserRoleScopeSearch.builder().query("kow")));
		assertEquals(Collections.singletonList(multi.getUuid()), uuidsFor(UserRoleScopeSearch.builder().query("alice_s")));
		assertEquals(Collections.singletonList(multi.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().query("Alice Kowalski")));
		assertEquals(Collections.singletonList(multi.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().query("Kowalski, Alice")));
		assertEquals(Collections.singletonList(multi.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().query(aliceUser.getSystemId())));
		assertEquals(Collections.singletonList(bobScope.getUuid()), uuidsFor(UserRoleScopeSearch.builder().query("smit")));
		assertEquals(Collections.emptyList(), uuidsFor(UserRoleScopeSearch.builder().query("%kow")));
		assertEquals(Collections.emptyList(), uuidsFor(UserRoleScopeSearch.builder().query("Al_ce")));
	}
	
	@Test
	public void getUserRoleScopes_shouldFilterByUserRoleLocationOperationTypeEnabledAndVoided() {
		UserRoleScope activeReceipt = dao.saveUserRoleScope(
		    buildScope(aliceUser, providerRole, parentLocation, true, StockOperationType.RECEIPT, true, true, false));
		UserRoleScope disabledAdjustment = dao.saveUserRoleScope(
		    buildScope(bobUser, secondRole, childLocation, false, StockOperationType.ADJUSTMENT, false, true, false));
		UserRoleScope voidedScope = dao.saveUserRoleScope(
		    buildScope(aliceUser, secondRole, parentLocation, false, StockOperationType.RECEIPT, true, true, true));
		
		// voiding a child location excludes that parent scope from a location search
		UserRoleScope voidedChildLocScope = buildScope(bobUser, providerRole, parentLocation, false,
		    StockOperationType.RECEIPT, true, true, false);
		voidedChildLocScope.getUserRoleScopeLocations().iterator().next().setVoided(true);
		dao.saveUserRoleScope(voidedChildLocScope);
		Context.flushSession();
		
		assertEquals(3, uuidsFor(UserRoleScopeSearch.builder()).size());
		assertEquals(4, uuidsFor(UserRoleScopeSearch.builder().includeVoided(true)).size());
		assertEquals(Arrays.asList(voidedScope.getUuid(), activeReceipt.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().user(aliceUser).includeVoided(true)));
		assertEquals(Arrays.asList(voidedChildLocScope.getUuid(), disabledAdjustment.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().user(bobUser)));
		assertEquals(Collections.singletonList(disabledAdjustment.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().role(secondRole)));
		assertEquals(Collections.singletonList(activeReceipt.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().location(parentLocation)));
		assertEquals(Collections.singletonList(disabledAdjustment.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().operationType(StockOperationType.ADJUSTMENT)));
		assertEquals(Collections.singletonList(disabledAdjustment.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().enabled(false)));
		assertEquals(Arrays.asList(voidedChildLocScope.getUuid(), activeReceipt.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().enabled(true)));
	}
	
	@Test
	public void getFlattenedUserRoleScopesByUser_shouldFilterByOperationTypeAndInputs() {
		UserRoleScope scope = dao.saveUserRoleScope(
		    buildScope(aliceUser, providerRole, childLocation, false, StockOperationType.ADJUSTMENT, true, true, false));
		Context.flushSession();
		Set<Role> roles = Collections.singleton(providerRole);
		
		assertTrue(dao.getFlattenedUserRoleScopesByUser(null, roles, childLocation, null).isEmpty());
		assertTrue(dao.getFlattenedUserRoleScopesByUser(aliceUser, null, childLocation, null).isEmpty());
		assertTrue(dao.getFlattenedUserRoleScopesByUser(aliceUser, Collections.emptySet(), childLocation, null).isEmpty());
		
		List<PrivilegeScope> adjustmentScopes = dao.getFlattenedUserRoleScopesByUser(aliceUser, roles, childLocation,
		    StockOperationType.ADJUSTMENT);
		List<PrivilegeScope> receiptScopes = dao.getFlattenedUserRoleScopesByUser(aliceUser, roles, childLocation,
		    StockOperationType.RECEIPT);
		
		assertEquals(1, adjustmentScopes.size());
		assertEquals(StockOperationType.ADJUSTMENT, adjustmentScopes.get(0).getStockOperationType());
		assertEquals(childLocation.getUuid(), adjustmentScopes.get(0).getLocationUuid());
		assertTrue(receiptScopes.isEmpty());
		
		// voided child operation type stops matching even when scope stays active
		scope.getUserRoleScopeOperationTypes().iterator().next().setVoided(true);
		Context.flushSession();
		assertTrue(
		    dao.getFlattenedUserRoleScopesByUser(aliceUser, roles, childLocation, StockOperationType.ADJUSTMENT).isEmpty());
	}
	
	@Test
	public void getActiveUsersAssignedForScope_shouldDeduplicateWhenUserMatchesViaAncestorAndDirectScopes() {
		dao.saveUserRoleScope(
		    buildScope(aliceUser, providerRole, parentLocation, true, StockOperationType.RECEIPT, true, true, false));
		dao.saveUserRoleScope(
		    buildScope(aliceUser, providerRole, childLocation, false, StockOperationType.ADJUSTMENT, true, true, false));
		Context.flushSession();
		
		List<Integer> userIds = dao.getActiveUsersAssignedForScope(childLocation.getId(),
		    Collections.singletonList(providerRole.getRole()));
		assertEquals(Collections.singletonList(aliceUser.getUserId()), userIds);
	}
	
	@Test
	public void getLocationIdsByUuid_shouldResolveMatchingLocationsAndHandleEmptyInputs() {
		assertTrue(dao.getLocationIdsByUuid(null).isEmpty());
		assertTrue(dao.getLocationIdsByUuid(Collections.emptyList()).isEmpty());
		
		Map<String, Integer> resolved = dao
		        .getLocationIdsByUuid(Arrays.asList(parentLocation.getUuid(), childLocation.getUuid(), "missing-uuid"));
		assertEquals(2, resolved.size());
		assertEquals(parentLocation.getId(), resolved.get(parentLocation.getUuid()));
		assertEquals(childLocation.getId(), resolved.get(childLocation.getUuid()));
	}
	
	@Test
	public void getUserRoleScopes_shouldPageAndCountMatchingResultsInDatabase() {
		UserRoleScope first = dao.saveUserRoleScope(
		    buildScope(aliceUser, providerRole, parentLocation, true, StockOperationType.RECEIPT, true, true, false));
		UserRoleScope second = dao.saveUserRoleScope(
		    buildScope(aliceUser, secondRole, childLocation, false, StockOperationType.ADJUSTMENT, true, true, false));
		UserRoleScope third = dao.saveUserRoleScope(
		    buildScope(bobUser, providerRole, parentLocation, false, StockOperationType.STOCK_ISSUE, true, true, false));
		dao.saveUserRoleScope(
		    buildScope(bobUser, secondRole, parentLocation, false, StockOperationType.RECEIPT, true, true, true));
		Context.flushSession();
		
		UserRoleScopeSearch activeSearch = UserRoleScopeSearch.builder().build();
		List<UserRoleScope> allActive = dao.getUserRoleScopes(activeSearch);
		assertEquals(Arrays.asList(third.getUuid(), second.getUuid(), first.getUuid()),
		    allActive.stream().map(UserRoleScope::getUuid).collect(Collectors.toList()));
		assertEquals(3L, dao.countUserRoleScopes(activeSearch));
		assertEquals(4L, dao.countUserRoleScopes(UserRoleScopeSearch.builder().includeVoided(true).build()));
		
		assertEquals(Arrays.asList(third.getUuid(), second.getUuid()),
		    dao.getUserRoleScopes(activeSearch, 0, 2).stream().map(UserRoleScope::getUuid).collect(Collectors.toList()));
		assertEquals(Collections.singletonList(first.getUuid()),
		    dao.getUserRoleScopes(activeSearch, 2, 2).stream().map(UserRoleScope::getUuid).collect(Collectors.toList()));
		assertEquals(Collections.singletonList(third.getUuid()),
		    dao.getUserRoleScopes(activeSearch, -1, 1).stream().map(UserRoleScope::getUuid).collect(Collectors.toList()));
		assertTrue(dao.getUserRoleScopes(activeSearch, 3, 2).isEmpty());
		assertTrue(dao.getUserRoleScopes(activeSearch, 0, 0).isEmpty());
		
		UserRoleScopeSearch aliceQuery = UserRoleScopeSearch.builder().query("Alice Kowalski").build();
		assertEquals(2L, dao.countUserRoleScopes(aliceQuery));
		assertEquals(1, dao.getUserRoleScopes(aliceQuery, 1, 1).size());
	}
	
	private List<String> uuidsFor(UserRoleScopeSearch.UserRoleScopeSearchBuilder search) {
		return dao.getUserRoleScopes(search.build()).stream().map(UserRoleScope::getUuid).collect(Collectors.toList());
	}
	
	private UserRoleScope buildScope(User user, Role role, Location location, boolean enableDescendants,
	        StockOperationType operationType, boolean enabled, boolean permanent, boolean voided) {
		UserRoleScope scope = new UserRoleScope();
		scope.setUser(user);
		scope.setRole(role);
		scope.setEnabled(enabled);
		scope.setPermanent(permanent);
		scope.setVoided(voided);
		UserRoleScopeLocation scopeLocation = new UserRoleScopeLocation();
		scopeLocation.setUserRoleScope(scope);
		scopeLocation.setLocation(location);
		scopeLocation.setEnableDescendants(enableDescendants);
		Set<UserRoleScopeLocation> locs = new LinkedHashSet<>();
		locs.add(scopeLocation);
		scope.setUserRoleScopeLocations(locs);
		UserRoleScopeOperationType scopeOp = new UserRoleScopeOperationType();
		scopeOp.setUserRoleScope(scope);
		scopeOp.setStockOperationType(operationType);
		Set<UserRoleScopeOperationType> ops = new LinkedHashSet<>();
		ops.add(scopeOp);
		scope.setUserRoleScopeOperationTypes(ops);
		return scope;
	}
	
	private User createUser(String username, String givenName, String middleName, String familyName, Role role) {
		Person person = new Person();
		person.setGender("F");
		person.addName(new PersonName(givenName, middleName, familyName));
		person = Context.getPersonService().savePerson(person);
		
		User user = new User();
		user.setPerson(person);
		user.setUsername(username);
		user.addRole(role);
		return Context.getUserService().createUser(user, "TestPassword123!");
	}
}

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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.apache.commons.lang.time.DateUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.db.hibernate.DbSessionFactory;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.EntityUtil;
import org.openmrs.module.stockmanagement.api.db.UserRoleScopeDAO;
import org.openmrs.module.stockmanagement.api.dto.PrivilegeScope;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class HibernateUserRoleScopeDAOTest extends BaseModuleContextSensitiveTest {
	
	@Autowired
	private UserRoleScopeDAO dao;
	
	@Autowired
	private DbSessionFactory sessionFactory;
	
	private Location parentLocation;
	
	private Location childLocation;
	
	private Location grandchildLocation;
	
	private Party childParty;
	
	private Role providerRole;
	
	private Role secondaryRole;
	
	private User alphaUser;
	
	private User betaUser;
	
	@BeforeEach
	public void setup() throws Exception {
		initializeInMemoryDatabase();
		executeDataSet(EntityUtil.STOCK_MANAGEMENT_DATA_SET);
		
		parentLocation = createLocation("Parent Warehouse", null);
		childLocation = createLocation("Child Clinic", parentLocation);
		grandchildLocation = createLocation("Grandchild Ward", childLocation);
		childParty = createParty(childLocation);
		
		providerRole = Context.getUserService().getRole("Provider");
		secondaryRole = new Role("DAO Test Role", "Secondary role");
		Context.getUserService().saveRole(secondaryRole);
		
		alphaUser = createUser("alpha_user", "SYS100", "Alice", "Wonder");
		betaUser = createUser("beta_user", "SYS200", "Bob", "Builder");
	}
	
	@Test
	public void saveUserRoleScope_shouldSaveAndLoadAllPropertiesAndEnumOperationType() {
		Date activeFrom = DateUtils.addDays(new Date(), -2);
		Date activeTo = DateUtils.addDays(new Date(), 5);
		
		UserRoleScope scope = new UserRoleScope();
		scope.setUser(alphaUser);
		scope.setRole(providerRole);
		scope.setPermanent(false);
		scope.setActiveFrom(activeFrom);
		scope.setActiveTo(activeTo);
		scope.setEnabled(true);
		
		UserRoleScopeLocation scopeLocation = new UserRoleScopeLocation();
		scopeLocation.setLocation(parentLocation);
		scopeLocation.setEnableDescendants(true);
		scope.addUserRoleScopeLocation(scopeLocation);
		
		UserRoleScopeOperationType scopeOperationType = new UserRoleScopeOperationType();
		scopeOperationType.setStockOperationType(StockOperationType.STOCK_ISSUE);
		scope.addUserRoleScopeOperationType(scopeOperationType);
		
		dao.saveUserRoleScope(scope);
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScope byId = dao.getUserRoleScope(scope.getId());
		UserRoleScope byUuid = dao.getUserRoleScopeByUuid(scope.getUuid());
		assertNotNull(byId);
		assertNotNull(byUuid);
		assertThat(byUuid, hasProperty("uuid", is(scope.getUuid())));
		assertThat(byUuid, hasProperty("user", is(alphaUser)));
		assertThat(byUuid, hasProperty("role", is(providerRole)));
		assertThat(byUuid, hasProperty("permanent", is(false)));
		assertThat(byUuid, hasProperty("enabled", is(true)));
		assertEquals(1, byUuid.getUserRoleScopeLocations().size());
		UserRoleScopeLocation loadedLoc = byUuid.getUserRoleScopeLocations().iterator().next();
		assertEquals(parentLocation, loadedLoc.getLocation());
		assertTrue(loadedLoc.getEnableDescendants());
		assertEquals(1, byUuid.getUserRoleScopeOperationTypes().size());
		UserRoleScopeOperationType loadedOpType = byUuid.getUserRoleScopeOperationTypes().iterator().next();
		assertEquals(StockOperationType.STOCK_ISSUE, loadedOpType.getStockOperationType());
		
		Object stored = sessionFactory.getCurrentSession()
		        .createSQLQuery("select operation_type from stockmgmt_user_role_scope_operation_type where uuid = :uuid")
		        .setParameter("uuid", loadedOpType.getUuid()).uniqueResult();
		assertEquals("STOCK_ISSUE", stored);
	}
	
	@Test
	public void getUserRoleScope_shouldReturnNullWhenMissing() {
		assertNull(dao.getUserRoleScope(-99999));
		assertNull(dao.getUserRoleScopeByUuid("missing-uuid"));
	}
	
	@Test
	public void getUserRoleScopes_shouldFilterByAllSearchCriteriaAndExcludeWildcardAbuse() {
		UserRoleScope matching = saveScope(alphaUser, providerRole, parentLocation, true, StockOperationType.ADJUSTMENT,
		    true, true, null, null, false);
		UserRoleScope disabledSecondary = saveScope(betaUser, secondaryRole, childLocation, false,
		    StockOperationType.RECEIPT, false, true, null, null, false);
		UserRoleScope voidedScope = saveScope(alphaUser, providerRole, grandchildLocation, false, StockOperationType.RECEIPT,
		    true, true, null, null, true);
		Context.flushSession();
		Context.clearSession();
		
		// Query matches username, systemId, and person name case-insensitively across tokens
		assertEquals(Collections.singletonList(matching.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().query("ali won").build()));
		assertEquals(Collections.singletonList(matching.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().query("Wonder, Alice").build()));
		assertEquals(Collections.singletonList(matching.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().query("Wonder,Alice").build()));
		assertEquals(Collections.singletonList(matching.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().query("SYS1").build()));
		assertEquals(Collections.singletonList(disabledSecondary.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().query("beta_").includeVoided(false).build()));
		
		// Wildcard characters must be escaped literally
		assertEquals(Collections.emptyList(), uuidsFor(UserRoleScopeSearch.builder().query("%User").build()));
		assertEquals(Collections.emptyList(), uuidsFor(UserRoleScopeSearch.builder().query("%").build()));
		assertEquals(Collections.emptyList(), uuidsFor(UserRoleScopeSearch.builder().query("a_pha").build()));
		
		// Exact entity/enum filters
		assertEquals(Collections.singletonList(disabledSecondary.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().user(betaUser).role(secondaryRole).enabled(false).build()));
		assertEquals(Collections.singletonList(matching.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().location(parentLocation).build()));
		assertEquals(Collections.singletonList(matching.getUuid()),
		    uuidsFor(UserRoleScopeSearch.builder().operationType(StockOperationType.ADJUSTMENT).build()));
		
		// Voided scopes excluded by default, included when requested
		assertFalse(uuidsFor(UserRoleScopeSearch.builder().user(alphaUser).build()).contains(voidedScope.getUuid()));
		assertTrue(uuidsFor(UserRoleScopeSearch.builder().user(alphaUser).includeVoided(true).build())
		        .contains(voidedScope.getUuid()));
		
		// Count & pagination
		UserRoleScopeSearch allActive = UserRoleScopeSearch.builder().build();
		assertEquals(2L, dao.getUserRoleScopeCount(allActive));
		assertEquals(1, dao.getUserRoleScopes(allActive, 0, 1).size());
		
		UserRoleScopeSearch allIncludingVoided = UserRoleScopeSearch.builder().includeVoided(true).build();
		assertEquals(3L, dao.getUserRoleScopeCount(allIncludingVoided));
		List<UserRoleScope> pageOne = dao.getUserRoleScopes(allIncludingVoided, 0, 2);
		List<UserRoleScope> pageTwo = dao.getUserRoleScopes(allIncludingVoided, 2, 2);
		assertEquals(2, pageOne.size());
		assertEquals(1, pageTwo.size());
		assertFalse(pageOne.stream().anyMatch(s -> s.getUuid().equals(pageTwo.get(0).getUuid())));
		assertEquals(1, dao.getUserRoleScopes(allIncludingVoided, -1, 1).size());
		assertEquals(0, dao.getUserRoleScopes(allIncludingVoided, 3, 2).size());
		assertEquals(0, dao.getUserRoleScopes(allIncludingVoided, 0, 0).size());
	}
	
	@Test
	public void getUserRoleScopes_shouldIgnoreVoidedChildLocationsAndOperationTypes() {
		UserRoleScope scope = saveScope(alphaUser, providerRole, parentLocation, false, StockOperationType.ADJUSTMENT, true,
		    true, null, null, false);
		scope.getUserRoleScopeLocations().forEach(l -> l.setVoided(true));
		scope.getUserRoleScopeOperationTypes().forEach(o -> o.setVoided(true));
		dao.saveUserRoleScope(scope);
		Context.flushSession();
		Context.clearSession();
		
		assertTrue(dao.getUserRoleScopes(UserRoleScopeSearch.builder().location(parentLocation).build()).isEmpty());
		assertTrue(dao.getUserRoleScopes(UserRoleScopeSearch.builder().operationType(StockOperationType.ADJUSTMENT).build())
		        .isEmpty());
	}
	
	@Test
	public void getFlattenedUserRoleScopesByUser_shouldFilterByDateWindowEnabledLocationAndOperationType() {
		saveScope(alphaUser, providerRole, parentLocation, true, StockOperationType.ADJUSTMENT, true, true, null, null,
		    false);
		saveScope(alphaUser, secondaryRole, childLocation, false, StockOperationType.RECEIPT, true, false,
		    DateUtils.addDays(new Date(), -1), DateUtils.addDays(new Date(), 1), false);
		// Expired, not-yet-active, and disabled scopes must be excluded
		saveScope(alphaUser, providerRole, childLocation, false, StockOperationType.RETURN, true, false,
		    DateUtils.addDays(new Date(), -10), DateUtils.addDays(new Date(), -2), false);
		saveScope(alphaUser, providerRole, childLocation, false, StockOperationType.TRANSFER_OUT, true, false,
		    DateUtils.addDays(new Date(), 2), DateUtils.addDays(new Date(), 5), false);
		saveScope(alphaUser, providerRole, childLocation, false, StockOperationType.DISPOSED, false, true, null, null,
		    false);
		Context.flushSession();
		
		Set<Role> roles = new HashSet<>(Arrays.asList(providerRole, secondaryRole));
		List<PrivilegeScope> childAdjustment = dao.getFlattenedUserRoleScopesByUser(alphaUser, roles, childLocation,
		    StockOperationType.ADJUSTMENT);
		assertEquals(1, childAdjustment.size());
		assertEquals(childLocation.getUuid(), childAdjustment.get(0).getLocationUuid());
		assertEquals(childParty.getUuid(), childAdjustment.get(0).getPartyUuid());
		
		// Location with no party yet is still covered when descendants enabled
		List<PrivilegeScope> grandchildAll = dao.getFlattenedUserRoleScopesByUser(alphaUser, roles, grandchildLocation,
		    null);
		assertEquals(1, grandchildAll.size());
		assertEquals(StockOperationType.ADJUSTMENT, grandchildAll.get(0).getStockOperationType());
		assertNull(grandchildAll.get(0).getPartyUuid());
		
		List<PrivilegeScope> allChild = dao.getFlattenedUserRoleScopesByUser(alphaUser, roles, childLocation, null);
		assertEquals(2, allChild.size());
		
		assertTrue(dao.getFlattenedUserRoleScopesByUser(null, roles, childLocation, null).isEmpty());
		assertTrue(dao.getFlattenedUserRoleScopesByUser(alphaUser, null, childLocation, null).isEmpty());
		assertTrue(dao.getFlattenedUserRoleScopesByUser(alphaUser, Collections.emptySet(), childLocation, null).isEmpty());
	}
	
	@Test
	public void getActiveUsersAssignedForScopeAndLocationLookup_shouldWorkAcrossHierarchy() {
		saveScope(alphaUser, providerRole, parentLocation, true, StockOperationType.RECEIPT, true, true, null, null, false);
		saveScope(betaUser, providerRole, childLocation, false, StockOperationType.RECEIPT, false, true, null, null, false);
		Context.flushSession();
		
		List<Integer> users = dao.getActiveUsersAssignedForScope(grandchildLocation.getId(),
		    Collections.singletonList(providerRole.getRole()));
		assertEquals(Collections.singletonList(alphaUser.getId()), users);
		
		Map<String, Integer> ids = dao
		        .getLocationIdsByUuids(Arrays.asList(parentLocation.getUuid(), childLocation.getUuid(), "missing-uuid"));
		assertEquals(2, ids.size());
		assertEquals(parentLocation.getId(), ids.get(parentLocation.getUuid()));
		assertEquals(childLocation.getId(), ids.get(childLocation.getUuid()));
		assertTrue(dao.getActiveUsersAssignedForScope(null, Collections.singletonList(providerRole.getRole())).isEmpty());
		assertTrue(dao.getActiveUsersAssignedForScope(grandchildLocation.getId(), null).isEmpty());
		assertTrue(dao.getActiveUsersAssignedForScope(grandchildLocation.getId(), Collections.emptyList()).isEmpty());
		
		assertTrue(dao.getLocationIdsByUuids(Collections.emptyList()).isEmpty());
		assertTrue(dao.getLocationIdsByUuids(null).isEmpty());
	}
	
	private List<String> uuidsFor(UserRoleScopeSearch search) {
		return dao.getUserRoleScopes(search).stream().map(UserRoleScope::getUuid)
		        .collect(java.util.stream.Collectors.toList());
	}
	
	private Location createLocation(String name, Location parent) {
		Location location = new Location();
		location.setName(name + " " + UUID.randomUUID().toString().substring(0, 6));
		location.setParentLocation(parent);
		return Context.getLocationService().saveLocation(location);
	}
	
	private Party createParty(Location location) {
		Party party = new Party();
		party.setLocation(location);
		party.setCreator(Context.getAuthenticatedUser());
		party.setDateCreated(new Date());
		sessionFactory.getCurrentSession().saveOrUpdate(party);
		return party;
	}
	
	private User createUser(String username, String systemId, String givenName, String familyName) {
		Person person = new Person();
		person.setGender("F");
		person.addName(new PersonName(givenName, null, familyName));
		person = Context.getPersonService().savePerson(person);
		
		User user = new User(person);
		user.setUsername(username);
		user.setSystemId(systemId);
		return Context.getUserService().createUser(user, "TestPassword123!");
	}
	
	private UserRoleScope saveScope(User user, Role role, Location location, boolean enableDescendants,
	        StockOperationType operationType, boolean enabled, boolean permanent, Date activeFrom, Date activeTo,
	        boolean voided) {
		UserRoleScope scope = new UserRoleScope();
		scope.setUser(user);
		scope.setRole(role);
		scope.setEnabled(enabled);
		scope.setPermanent(permanent);
		scope.setActiveFrom(activeFrom);
		scope.setActiveTo(activeTo);
		scope.setVoided(voided);
		
		UserRoleScopeLocation scopeLocation = new UserRoleScopeLocation();
		scopeLocation.setLocation(location);
		scopeLocation.setEnableDescendants(enableDescendants);
		scope.addUserRoleScopeLocation(scopeLocation);
		
		UserRoleScopeOperationType scopeOperationType = new UserRoleScopeOperationType();
		scopeOperationType.setStockOperationType(operationType);
		scope.addUserRoleScopeOperationType(scopeOperationType);
		
		return dao.saveUserRoleScope(scope);
	}
}

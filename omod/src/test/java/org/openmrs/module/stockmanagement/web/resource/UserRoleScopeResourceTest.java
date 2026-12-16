/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.web.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.context.Context;
import org.openmrs.api.db.hibernate.DbSessionFactory;
import org.openmrs.module.stockmanagement.EntityUtil;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.dao.StockManagementDao;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeDTO;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeLocationDTO;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeOperationTypeDTO;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.api.ValidationException;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.module.webservices.rest.web.resource.impl.AlreadyPaged;
import org.openmrs.web.test.jupiter.BaseModuleWebContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Context-sensitive test proving that a valid user role scope saves through
 * {@link UserRoleScopeResource#save}: the explicit validator run must bind to the delegate, or
 * rejectIfEmptyOrWhitespace reads the fields from an empty target and rejects every scope.
 */
public class UserRoleScopeResourceTest extends BaseModuleWebContextSensitiveTest {
	
	@Autowired
	DbSessionFactory sessionFactory;
	
	private StockManagementDao daoInstance;
	
	private UserRoleScopeResource resource = new UserRoleScopeResource();
	
	// the user a built scope DTO belongs to; set as a side effect of buildValidScopeDto
	private User targetUser;
	
	private StockManagementDao dao() {
		if (daoInstance == null) {
			daoInstance = new StockManagementDao();
			daoInstance.setSessionFactory(sessionFactory);
		}
		return daoInstance;
	}
	
	@BeforeEach
	public void setup() throws Exception {
		initializeInMemoryDatabase();
		executeDataSet(EntityUtil.STOCK_MANAGEMENT_DATA_SET);
		grantAuthenticatedUserRoleScopesPrivileges();
	}
	
	private void grantAuthenticatedUserRoleScopesPrivileges() {
		Privilege mutate = Context.getUserService().getPrivilege(Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE);
		if (mutate == null) {
			mutate = Context.getUserService().savePrivilege(new Privilege(
			        Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE, "Able to create and update user role scopes"));
		}
		Privilege app = Context.getUserService().getPrivilege(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES);
		if (app == null) {
			app = Context.getUserService().savePrivilege(
			    new Privilege(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES, "Able to view user role scopes"));
		}
		Role administrator = new Role();
		administrator.setRole("User role scope administrator");
		administrator.setDescription("Grants user role scope management");
		administrator.addPrivilege(mutate);
		administrator.addPrivilege(app);
		Context.getUserService().saveRole(administrator);
		// the authorization checks run against the user context's cached instance, so grant the
		// role there; persisting it on the user is unnecessary for these tests and saveUser
		// trips over the test dataset's admin person
		Set<Role> roles = new HashSet<>(Context.getAuthenticatedUser().getRoles());
		roles.add(administrator);
		Context.getAuthenticatedUser().setRoles(roles);
	}
	
	private int scopedUserCount;
	
	private User createScopedUser() {
		Person person = new Person();
		person.setGender("F");
		person.addName(new PersonName("Scope", null, "Target"));
		person = Context.getPersonService().savePerson(person);
		
		User user = new User();
		user.setPerson(person);
		user.setUsername("scopescope" + scopedUserCount++);
		user.addRole(Context.getUserService().getRole("Provider"));
		return Context.getUserService().createUser(user, " ScopeTest123 ");
	}
	
	private UserRoleScopeDTO buildValidScopeDto() {
		// a scope managed by the authenticated admin must belong to a different user
		targetUser = createScopedUser();
		
		StockOperationType operationType = StockOperationType.ADJUSTMENT;
		
		UserRoleScopeLocationDTO locationDto = new UserRoleScopeLocationDTO();
		locationDto.setLocationUuid(Context.getLocationService().getLocation(1).getUuid());
		locationDto.setEnableDescendants(false);
		
		UserRoleScopeOperationTypeDTO operationTypeDto = new UserRoleScopeOperationTypeDTO();
		operationTypeDto.setOperationType(operationType.getOperationType());
		
		UserRoleScopeDTO dto = new UserRoleScopeDTO();
		dto.setUserUuid(targetUser.getUuid());
		dto.setRole("Provider");
		dto.setPermanent(true);
		dto.setEnabled(true);
		List<UserRoleScopeLocationDTO> locations = new ArrayList<>();
		locations.add(locationDto);
		dto.setLocations(locations);
		List<UserRoleScopeOperationTypeDTO> operationTypes = new ArrayList<>();
		operationTypes.add(operationTypeDto);
		dto.setOperationTypes(operationTypes);
		return dto;
	}
	
	@Test
	public void save_shouldSaveAValidScope() {
		UserRoleScopeDTO saved = resource.save(buildValidScopeDto());
		
		assertNotNull(saved);
		assertNotNull(saved.getUuid());
		assertEquals(targetUser.getUuid(), saved.getUserUuid());
		assertEquals("Provider", saved.getRole());
		assertNotNull(saved.getLocations());
		assertEquals(1, saved.getLocations().size());
		assertNotNull(saved.getOperationTypes());
		assertEquals(1, saved.getOperationTypes().size());
	}
	
	@Test
	public void save_shouldStillRejectAnInvalidScope() {
		UserRoleScopeDTO dto = buildValidScopeDto();
		dto.setRole(null);
		
		try {
			resource.save(dto);
			fail("Expected a ValidationException to be thrown");
		}
		catch (ValidationException e) {
			assertNotNull(e.getMessage());
		}
	}
	
	@Test
	@SuppressWarnings("unchecked")
	public void search_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			resource.save(buildValidScopeDto());
		}
		List<String> allUuids = uuidsIn(resource.doSearch(contextFor(0, 50)));
		assertTrue(allUuids.size() >= 3);
		
		assertEquals(allUuids.subList(1, 3), uuidsIn(resource.doSearch(contextFor(1, 2))));
		
		List<String> walkedUuids = new ArrayList<>();
		int startIndex = 0;
		AlreadyPaged<UserRoleScopeDTO> page;
		do {
			page = (AlreadyPaged<UserRoleScopeDTO>) resource.doSearch(contextFor(startIndex, 2));
			walkedUuids.addAll(uuidsIn(page));
			// the REST next link points at startIndex + limit
			startIndex += 2;
		} while (page.hasMoreResults());
		assertEquals(allUuids, walkedUuids);
	}
	
	private RequestContext contextFor(int startIndex, int limit) {
		RequestContext context = new RequestContext();
		context.setRequest(new MockHttpServletRequest());
		context.setStartIndex(startIndex);
		context.setLimit(limit);
		return context;
	}
	
	@SuppressWarnings("unchecked")
	private List<String> uuidsIn(PageableResult result) {
		return ((AlreadyPaged<UserRoleScopeDTO>) result).getPageOfResults().stream().map(UserRoleScopeDTO::getUuid)
		        .collect(Collectors.toList());
	}
}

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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.apache.commons.lang.time.DateUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.ValidationException;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.EntityUtil;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.StockManagementException;
import org.openmrs.module.stockmanagement.api.UserRoleScopeService;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeDTO;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeLocationDTO;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeOperationTypeDTO;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.webservices.rest.SimpleObject;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.util.PrivilegeConstants;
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
	private UserRoleScopeService userRoleScopeService;
	
	private UserRoleScopeResource resource = new UserRoleScopeResource();
	
	// the user a built scope DTO belongs to; set as a side effect of buildValidScopeDto
	private User targetUser;
	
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
	
	private User createScopedUser() {
		Person person = new Person();
		person.setGender("F");
		person.addName(new PersonName("Scope", null, "Target"));
		person = Context.getPersonService().savePerson(person);
		
		User user = new User();
		user.setPerson(person);
		user.setUsername("scopescope");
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
		assertEquals("Scope", saved.getUserGivenName());
		assertEquals("Target", saved.getUserFamilyName());
		assertEquals("Provider", saved.getRole());
		assertNotNull(saved.getLocations());
		assertEquals(1, saved.getLocations().size());
		assertEquals(Context.getLocationService().getLocation(1).getName(), saved.getLocations().get(0).getLocationName());
		assertNotNull(saved.getOperationTypes());
		assertEquals(1, saved.getOperationTypes().size());
		assertEquals(StockOperationType.ADJUSTMENT.getName(), saved.getOperationTypes().get(0).getOperationTypeName());
	}
	
	@Test
	public void save_shouldDefaultPermanentAndEnabledToFalseWhenNull() {
		UserRoleScopeDTO dto = buildValidScopeDto();
		Date now = new Date();
		dto.setPermanent(null);
		dto.setEnabled(null);
		dto.setActiveFrom(now);
		dto.setActiveTo(DateUtils.addDays(now, 3));
		
		UserRoleScopeDTO saved = resource.save(dto);
		
		assertEquals(false, saved.getPermanent());
		assertEquals(false, saved.getEnabled());
		assertNotNull(saved.getActiveFrom());
		assertNotNull(saved.getActiveTo());
	}
	
	@Test
	public void save_shouldIncludeRequestedLocationUuidWhenLocationIsInvalid() {
		UserRoleScopeDTO dto = buildValidScopeDto();
		dto.getLocations().get(0).setLocationUuid("non-existent-location-uuid");
		
		StockManagementException ex = assertThrows(StockManagementException.class, () -> resource.save(dto));
		assertTrue(ex.getMessage().contains("non-existent-location-uuid"));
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
	public void save_shouldDefaultNullEnableDescendantsAndReplaceRemovedChildren() {
		UserRoleScopeDTO dto = buildValidScopeDto();
		dto.getLocations().get(0).setEnableDescendants(null);
		UserRoleScopeDTO saved = resource.save(dto);
		assertEquals(false, saved.getLocations().get(0).getEnableDescendants());
		
		Location newLocation = new Location();
		newLocation.setName("Updated Scope Location");
		newLocation = Context.getLocationService().saveLocation(newLocation);
		
		UserRoleScopeLocationDTO updatedLocation = new UserRoleScopeLocationDTO();
		updatedLocation.setLocationUuid(newLocation.getUuid());
		updatedLocation.setEnableDescendants(true);
		saved.setLocations(new ArrayList<>(Collections.singletonList(updatedLocation)));
		
		UserRoleScopeOperationTypeDTO updatedOp = new UserRoleScopeOperationTypeDTO();
		updatedOp.setOperationType(StockOperationType.RECEIPT.getOperationType());
		saved.setOperationTypes(new ArrayList<>(Collections.singletonList(updatedOp)));
		
		UserRoleScopeDTO updated = resource.save(saved);
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScopeDTO reloaded = resource.getByUniqueId(updated.getUuid());
		assertEquals(1, reloaded.getLocations().size());
		assertEquals(newLocation.getUuid(), reloaded.getLocations().get(0).getLocationUuid());
		assertEquals(true, reloaded.getLocations().get(0).getEnableDescendants());
		assertEquals(1, reloaded.getOperationTypes().size());
		assertEquals(StockOperationType.RECEIPT.getOperationType(), reloaded.getOperationTypes().get(0).getOperationType());
		
		UserRoleScope entity = userRoleScopeService.getUserRoleScopeByUuid(updated.getUuid());
		assertTrue(entity.getUserRoleScopeLocations().stream()
		        .anyMatch(l -> Boolean.TRUE.equals(l.getVoided()) && l.getVoidedBy() != null && l.getDateVoided() != null));
		assertTrue(entity.getUserRoleScopeOperationTypes().stream()
		        .anyMatch(o -> Boolean.TRUE.equals(o.getVoided()) && o.getVoidedBy() != null && o.getDateVoided() != null));
	}
	
	@Test
	public void getByUniqueId_shouldReturnChildCollectionsSortedNewestFirstWithIdTieBreak() {
		Location firstLocation = Context.getLocationService().getLocation(1);
		Location secondLocation = new Location();
		secondLocation.setName("Second Scope Location");
		secondLocation = Context.getLocationService().saveLocation(secondLocation);
		
		UserRoleScopeDTO saved = resource.save(buildValidScopeDto());
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScope entity = userRoleScopeService.getUserRoleScopeByUuid(saved.getUuid());
		Date baseDate = entity.getUserRoleScopeLocations().iterator().next().getDateCreated();
		UserRoleScopeLocation newer = new UserRoleScopeLocation();
		newer.setUserRoleScope(entity);
		newer.setLocation(secondLocation);
		newer.setEnableDescendants(false);
		newer.setCreator(Context.getAuthenticatedUser());
		newer.setDateCreated(DateUtils.addSeconds(baseDate, 10));
		entity.addUserRoleScopeLocation(newer);
		userRoleScopeService.saveUserRoleScope(entity);
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScopeDTO reloaded = resource.getByUniqueId(saved.getUuid());
		assertEquals(2, reloaded.getLocations().size());
		assertEquals(secondLocation.getUuid(), reloaded.getLocations().get(0).getLocationUuid());
		assertEquals(firstLocation.getUuid(), reloaded.getLocations().get(1).getLocationUuid());
	}
	
	@Test
	public void getByUniqueId_shouldReturnLocationsSavedTogetherInTheOrderSent() {
		Location firstLocation = Context.getLocationService().getLocation(1);
		Location secondLocation = new Location();
		secondLocation.setName("Tie-Break Location");
		secondLocation = Context.getLocationService().saveLocation(secondLocation);
		
		UserRoleScopeDTO dto = buildValidScopeDto();
		UserRoleScopeLocationDTO secondLocDto = new UserRoleScopeLocationDTO();
		secondLocDto.setLocationUuid(secondLocation.getUuid());
		secondLocDto.setEnableDescendants(true);
		dto.getLocations().add(secondLocDto);
		
		UserRoleScopeDTO saved = resource.save(dto);
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScopeDTO reloaded = resource.getByUniqueId(saved.getUuid());
		assertEquals(2, reloaded.getLocations().size());
		assertEquals(firstLocation.getUuid(), reloaded.getLocations().get(0).getLocationUuid());
		assertEquals(secondLocation.getUuid(), reloaded.getLocations().get(1).getLocationUuid());
	}
	
	@Test
	public void save_shouldLeaveSavedScopeUnchangedWhenChildUpdateIsRejected() {
		UserRoleScopeDTO initial = resource.save(buildValidScopeDto());
		String initialLocationUuid = initial.getLocations().get(0).getLocationUuid();
		Context.flushSession();
		Context.clearSession();
		
		Location newLocation = new Location();
		newLocation.setName("Rejected Update Location");
		newLocation = Context.getLocationService().saveLocation(newLocation);
		
		// Case 1: scalar changes + valid replacement location + invalid operation type
		UserRoleScopeLocationDTO validReplacementLocation = new UserRoleScopeLocationDTO();
		validReplacementLocation.setLocationUuid(newLocation.getUuid());
		validReplacementLocation.setEnableDescendants(true);
		
		UserRoleScopeOperationTypeDTO invalidOperationType = new UserRoleScopeOperationTypeDTO();
		invalidOperationType.setOperationType("NOT_A_VALID_OPERATION_TYPE");
		
		UserRoleScopeDTO rejectedByOpType = resource.getByUniqueId(initial.getUuid());
		rejectedByOpType.setEnabled(false);
		rejectedByOpType.setPermanent(false);
		rejectedByOpType.setActiveFrom(DateUtils.addDays(new Date(), -1));
		rejectedByOpType.setActiveTo(DateUtils.addDays(new Date(), 1));
		rejectedByOpType.setLocations(new ArrayList<>(Collections.singletonList(validReplacementLocation)));
		rejectedByOpType.setOperationTypes(new ArrayList<>(Collections.singletonList(invalidOperationType)));
		
		assertThrows(StockManagementException.class, () -> resource.save(rejectedByOpType));
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScopeDTO afterFailedOpType = resource.getByUniqueId(initial.getUuid());
		assertEquals(true, afterFailedOpType.getEnabled());
		assertEquals(true, afterFailedOpType.getPermanent());
		assertEquals(1, afterFailedOpType.getLocations().size());
		assertEquals(initialLocationUuid, afterFailedOpType.getLocations().get(0).getLocationUuid());
		assertEquals(false, afterFailedOpType.getLocations().get(0).getEnableDescendants());
		assertEquals(1, afterFailedOpType.getOperationTypes().size());
		assertEquals(StockOperationType.ADJUSTMENT.getOperationType(),
		    afterFailedOpType.getOperationTypes().get(0).getOperationType());
		
		// Case 2: valid first location followed by invalid second location
		UserRoleScopeLocationDTO invalidSecondLocation = new UserRoleScopeLocationDTO();
		invalidSecondLocation.setLocationUuid("non-existent-location-uuid");
		invalidSecondLocation.setEnableDescendants(false);
		
		UserRoleScopeOperationTypeDTO validOperationType = new UserRoleScopeOperationTypeDTO();
		validOperationType.setOperationType(StockOperationType.RECEIPT.getOperationType());
		
		afterFailedOpType.setEnabled(false);
		afterFailedOpType.setLocations(new ArrayList<>(Arrays.asList(validReplacementLocation, invalidSecondLocation)));
		afterFailedOpType.setOperationTypes(new ArrayList<>(Collections.singletonList(validOperationType)));
		
		assertThrows(StockManagementException.class, () -> resource.save(afterFailedOpType));
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScopeDTO afterFailedLocation = resource.getByUniqueId(initial.getUuid());
		assertEquals(true, afterFailedLocation.getEnabled());
		assertEquals(1, afterFailedLocation.getLocations().size());
		assertEquals(initialLocationUuid, afterFailedLocation.getLocations().get(0).getLocationUuid());
		assertEquals(1, afterFailedLocation.getOperationTypes().size());
		assertEquals(StockOperationType.ADJUSTMENT.getOperationType(),
		    afterFailedLocation.getOperationTypes().get(0).getOperationType());
	}
	
	@Test
	public void save_shouldLeaveSavedScopeUnchangedWhenSelfUpdateIsRejected() {
		UserRoleScopeDTO initial = resource.save(buildValidScopeDto());
		String initialLocationUuid = initial.getLocations().get(0).getLocationUuid();
		
		// Grant targetUser role-scope privileges so they can invoke resource.save on their own scope
		Role adminRole = Context.getUserService().getRole("User role scope administrator");
		Privilege getLocations = Context.getUserService().getPrivilege(PrivilegeConstants.GET_LOCATIONS);
		if (getLocations == null) {
			getLocations = Context.getUserService()
			        .savePrivilege(new Privilege(PrivilegeConstants.GET_LOCATIONS, "Get locations"));
		}
		adminRole.addPrivilege(getLocations);
		Context.getUserService().saveRole(adminRole);
		targetUser.addRole(adminRole);
		Context.getUserService().saveUser(targetUser);
		Context.flushSession();
		Context.clearSession();
		
		Location newLocation = new Location();
		newLocation.setName("Self Update Location");
		newLocation = Context.getLocationService().saveLocation(newLocation);
		
		Context.logout();
		Context.authenticate(targetUser.getUsername(), " ScopeTest123 ");
		
		UserRoleScopeLocationDTO updatedLocation = new UserRoleScopeLocationDTO();
		updatedLocation.setLocationUuid(newLocation.getUuid());
		updatedLocation.setEnableDescendants(true);
		
		UserRoleScopeDTO selfUpdate = resource.getByUniqueId(initial.getUuid());
		selfUpdate.setEnabled(false);
		selfUpdate.setLocations(new ArrayList<>(Collections.singletonList(updatedLocation)));
		
		assertThrows(ValidationException.class, () -> resource.save(selfUpdate));
		
		// Also verify service-level self-update rejection rolls back / evicts dirty session state even
		// if userUuid on the DTO was altered to pass DTO validation
		selfUpdate.setUserUuid("different-user-uuid");
		assertThrows(StockManagementException.class, () -> resource.save(selfUpdate));
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScopeDTO reloaded = resource.getByUniqueId(initial.getUuid());
		assertEquals(true, reloaded.getEnabled());
		assertEquals(1, reloaded.getLocations().size());
		assertEquals(initialLocationUuid, reloaded.getLocations().get(0).getLocationUuid());
		assertEquals(false, reloaded.getLocations().get(0).getEnableDescendants());
	}
	
	@Test
	public void doSearchAndDelete_shouldFilterPaginateAndVoidSelectedScopes() {
		UserRoleScopeDTO first = resource.save(buildValidScopeDto());
		
		UserRoleScopeDTO secondDto = buildValidScopeDto("scopesecond");
		secondDto.getOperationTypes().get(0).setOperationType(StockOperationType.RECEIPT.getOperationType());
		UserRoleScopeDTO second = resource.save(secondDto);
		Context.flushSession();
		
		MockHttpServletRequest searchRequest = new MockHttpServletRequest();
		searchRequest.setParameter("q", "scopescope");
		searchRequest.setParameter("operationType", StockOperationType.ADJUSTMENT.getOperationType());
		RequestContext searchContext = new RequestContext();
		searchContext.setRequest(searchRequest);
		searchContext.setStartIndex(0);
		searchContext.setLimit(10);
		SimpleObject searchResult = resource.search(searchContext);
		List<?> results = (List<?>) searchResult.get("results");
		assertEquals(1, results.size());
		
		MockHttpServletRequest pageZeroRequest = new MockHttpServletRequest();
		pageZeroRequest.setParameter("q", "scope");
		RequestContext pageZeroContext = new RequestContext();
		pageZeroContext.setRequest(pageZeroRequest);
		pageZeroContext.setStartIndex(0);
		pageZeroContext.setLimit(1);
		List<?> pageZeroResults = (List<?>) resource.search(pageZeroContext).get("results");
		assertEquals(1, pageZeroResults.size());
		
		RequestContext pageOneContext = new RequestContext();
		pageOneContext.setRequest(pageZeroRequest);
		pageOneContext.setStartIndex(1);
		pageOneContext.setLimit(1);
		List<?> pageOneResults = (List<?>) resource.search(pageOneContext).get("results");
		assertEquals(1, pageOneResults.size());
		assertFalse(
		    ((SimpleObject) pageZeroResults.get(0)).get("uuid").equals(((SimpleObject) pageOneResults.get(0)).get("uuid")));
		
		RequestContext outOfRangeContext = new RequestContext();
		outOfRangeContext.setRequest(pageZeroRequest);
		outOfRangeContext.setStartIndex(5);
		outOfRangeContext.setLimit(1);
		assertEquals(0, ((List<?>) resource.search(outOfRangeContext).get("results")).size());
		
		// Bulk delete both first and second via delegate + ids parameter
		MockHttpServletRequest deleteRequest = new MockHttpServletRequest();
		deleteRequest.setParameter("ids", second.getUuid());
		RequestContext deleteContext = new RequestContext();
		deleteContext.setRequest(deleteRequest);
		resource.delete(first, "No longer needed", deleteContext);
		Context.flushSession();
		Context.clearSession();
		
		assertNull(resource.getByUniqueId(first.getUuid()));
		assertNull(resource.getByUniqueId(second.getUuid()));
	}
	
	private UserRoleScopeDTO buildValidScopeDto(String username) {
		targetUser = createScopedUser(username);
		
		UserRoleScopeLocationDTO locationDto = new UserRoleScopeLocationDTO();
		locationDto.setLocationUuid(Context.getLocationService().getLocation(1).getUuid());
		locationDto.setEnableDescendants(false);
		
		UserRoleScopeOperationTypeDTO operationTypeDto = new UserRoleScopeOperationTypeDTO();
		operationTypeDto.setOperationType(StockOperationType.ADJUSTMENT.getOperationType());
		
		UserRoleScopeDTO dto = new UserRoleScopeDTO();
		dto.setUserUuid(targetUser.getUuid());
		dto.setRole("Provider");
		dto.setPermanent(true);
		dto.setEnabled(true);
		dto.setLocations(new ArrayList<>(Arrays.asList(locationDto)));
		dto.setOperationTypes(new ArrayList<>(Arrays.asList(operationTypeDto)));
		return dto;
	}
	
	private User createScopedUser(String username) {
		Person person = new Person();
		person.setGender("F");
		person.addName(new PersonName("Scope", null, "Target"));
		person = Context.getPersonService().savePerson(person);
		
		User user = new User();
		user.setPerson(person);
		user.setUsername(username);
		user.addRole(Context.getUserService().getRole("Provider"));
		return Context.getUserService().createUser(user, " ScopeTest123 ");
	}
}

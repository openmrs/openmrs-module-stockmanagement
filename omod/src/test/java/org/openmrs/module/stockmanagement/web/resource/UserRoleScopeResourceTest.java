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
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.time.DateUtils;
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
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.module.webservices.rest.web.resource.impl.AlreadyPaged;
import org.openmrs.module.webservices.rest.web.resource.impl.BasePageableResult;
import org.openmrs.module.webservices.rest.web.response.IllegalRequestException;
import org.openmrs.util.OpenmrsUtil;
import org.openmrs.web.test.jupiter.BaseModuleWebContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Context-sensitive test that exercises {@link UserRoleScopeResource} end to end, including the
 * explicit validator run on REST saves, search filtering, updates, and voiding.
 */
public class UserRoleScopeResourceTest extends BaseModuleWebContextSensitiveTest {
	
	@Autowired
	private UserRoleScopeService userRoleScopeService;
	
	private final UserRoleScopeResource resource = new UserRoleScopeResource();
	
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
	
	private User createScopedUser(String prefix) {
		Person person = new Person();
		person.setGender("F");
		person.addName(new PersonName("Scope", null, prefix + "Target"));
		person = Context.getPersonService().savePerson(person);
		
		User user = new User();
		user.setPerson(person);
		user.setUsername((prefix + UUID.randomUUID().toString().substring(0, 6)).toLowerCase());
		user.addRole(Context.getUserService().getRole("Provider"));
		return Context.getUserService().createUser(user, " ScopeTest123 ");
	}
	
	private UserRoleScopeDTO buildValidScopeDto() {
		return buildValidScopeDto("Primary", Context.getLocationService().getLocation(1), StockOperationType.ADJUSTMENT);
	}
	
	private UserRoleScopeDTO buildValidScopeDto(String userPrefix, Location location, StockOperationType operationType) {
		// a scope managed by the authenticated admin must belong to a different user
		targetUser = createScopedUser(userPrefix);
		
		UserRoleScopeLocationDTO locationDto = new UserRoleScopeLocationDTO();
		locationDto.setLocationUuid(location.getUuid());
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
		assertEquals(targetUser.getFamilyName(), saved.getUserFamilyName());
		assertEquals(targetUser.getGivenName(), saved.getUserGivenName());
		assertEquals("Provider", saved.getRole());
		assertNotNull(saved.getLocations());
		assertEquals(1, saved.getLocations().size());
		assertEquals(Context.getLocationService().getLocation(1).getName(), saved.getLocations().get(0).getLocationName());
		assertNotNull(saved.getOperationTypes());
		assertEquals(1, saved.getOperationTypes().size());
		assertEquals(StockOperationType.ADJUSTMENT.getName(), saved.getOperationTypes().get(0).getOperationTypeName());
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
	public void save_shouldNotThrow_whenLocationEnableDescendantsIsNull() {
		UserRoleScopeDTO dto = buildValidScopeDto();
		dto.getLocations().get(0).setEnableDescendants(null);
		
		UserRoleScopeDTO saved = resource.save(dto);
		assertNotNull(saved);
		assertFalse(saved.getLocations().get(0).getEnableDescendants());
	}
	
	@Test
	public void save_shouldDefaultPermanentAndEnabledToFalseWhenNull() {
		UserRoleScopeDTO dto = buildValidScopeDto();
		Date today = new Date();
		dto.setPermanent(null);
		dto.setEnabled(null);
		dto.setActiveFrom(today);
		dto.setActiveTo(DateUtils.addDays(today, 5));
		
		UserRoleScopeDTO saved = resource.save(dto);
		assertFalse(saved.getPermanent());
		assertFalse(saved.getEnabled());
	}
	
	@Test
	public void save_shouldIncludeRequestedLocationUuidWhenLocationIsInvalid() {
		UserRoleScopeDTO dto = buildValidScopeDto();
		dto.getLocations().get(0).setLocationUuid("missing-location-uuid");
		
		StockManagementException ex = assertThrows(StockManagementException.class, () -> resource.save(dto));
		assertTrue(ex.getMessage().contains("missing-location-uuid"));
	}
	
	@Test
	public void save_shouldReconcileLocationsAndOperationTypesOnUpdate() {
		Location firstLocation = Context.getLocationService().getLocation(1);
		Location secondLocation = new Location();
		secondLocation.setName("Updated Store " + UUID.randomUUID());
		secondLocation = Context.getLocationService().saveLocation(secondLocation);
		
		UserRoleScopeDTO created = resource.save(buildValidScopeDto("Update", firstLocation, StockOperationType.ADJUSTMENT));
		
		UserRoleScopeLocationDTO keptLocation = new UserRoleScopeLocationDTO();
		keptLocation.setLocationUuid(firstLocation.getUuid());
		keptLocation.setEnableDescendants(true);
		UserRoleScopeLocationDTO addedLocation = new UserRoleScopeLocationDTO();
		addedLocation.setLocationUuid(secondLocation.getUuid());
		addedLocation.setEnableDescendants(false);
		created.setLocations(Arrays.asList(keptLocation, addedLocation));
		
		UserRoleScopeOperationTypeDTO replacementOp = new UserRoleScopeOperationTypeDTO();
		replacementOp.setOperationType(StockOperationType.RECEIPT.getOperationType());
		created.setOperationTypes(Collections.singletonList(replacementOp));
		
		UserRoleScopeDTO updated = resource.save(created);
		assertEquals(2, updated.getLocations().size());
		assertTrue(updated.getLocations().stream()
		        .anyMatch(l -> firstLocation.getUuid().equals(l.getLocationUuid()) && l.getEnableDescendants()));
		assertEquals(1, updated.getOperationTypes().size());
		assertEquals(StockOperationType.RECEIPT.getOperationType(), updated.getOperationTypes().get(0).getOperationType());
		
		updated.setLocations(Collections.singletonList(addedLocation));
		UserRoleScopeDTO trimmed = resource.save(updated);
		Context.flushSession();
		Context.clearSession();
		assertEquals(1, trimmed.getLocations().size());
		assertEquals(secondLocation.getUuid(), trimmed.getLocations().get(0).getLocationUuid());
		
		UserRoleScope persisted = userRoleScopeService.getUserRoleScopeByUuid(trimmed.getUuid());
		UserRoleScopeLocation voidedLocation = persisted.getUserRoleScopeLocations().stream()
		        .filter(l -> firstLocation.getId().equals(l.getLocation().getId())).findFirst().orElse(null);
		assertNotNull(voidedLocation);
		assertTrue(voidedLocation.getVoided());
		assertNotNull(voidedLocation.getVoidedBy());
		assertNotNull(voidedLocation.getDateVoided());
		
		// Verify child locations and operation types return sorted newest dateCreated first across reloads
		Date futureDate = DateUtils.addSeconds(new Date(), 10);
		UserRoleScopeLocation newerLoc = new UserRoleScopeLocation();
		newerLoc.setUserRoleScope(persisted);
		newerLoc.setLocation(firstLocation);
		newerLoc.setEnableDescendants(false);
		newerLoc.setDateCreated(futureDate);
		persisted.getUserRoleScopeLocations().add(newerLoc);
		
		UserRoleScopeOperationType newerOp = new UserRoleScopeOperationType();
		newerOp.setUserRoleScope(persisted);
		newerOp.setStockOperationType(StockOperationType.STOCK_ISSUE);
		newerOp.setDateCreated(futureDate);
		persisted.getUserRoleScopeOperationTypes().add(newerOp);
		userRoleScopeService.saveUserRoleScope(persisted);
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScopeDTO reloadedDto = resource.getByUniqueId(trimmed.getUuid());
		assertEquals(Arrays.asList(firstLocation.getUuid(), secondLocation.getUuid()), Arrays.asList(
		    reloadedDto.getLocations().get(0).getLocationUuid(), reloadedDto.getLocations().get(1).getLocationUuid()));
		assertEquals(
		    Arrays.asList(StockOperationType.STOCK_ISSUE.getOperationType(), StockOperationType.RECEIPT.getOperationType()),
		    Arrays.asList(reloadedDto.getOperationTypes().get(0).getOperationType(),
		        reloadedDto.getOperationTypes().get(1).getOperationType()));
	}
	
	@Test
	public void getByUniqueId_shouldReturnLocationsSavedTogetherInTheOrderSent() {
		Location secondLocation = new Location();
		secondLocation.setName("Second Store " + UUID.randomUUID());
		secondLocation = Context.getLocationService().saveLocation(secondLocation);
		UserRoleScopeLocationDTO sentFirst = new UserRoleScopeLocationDTO();
		sentFirst.setLocationUuid(secondLocation.getUuid());
		sentFirst.setEnableDescendants(false);
		UserRoleScopeDTO dto = buildValidScopeDto();
		dto.getLocations().add(0, sentFirst);
		
		UserRoleScopeDTO saved = resource.save(dto);
		Context.flushSession();
		Context.clearSession();
		
		UserRoleScopeDTO reloaded = resource.getByUniqueId(saved.getUuid());
		assertEquals(secondLocation.getUuid(), reloaded.getLocations().get(0).getLocationUuid());
		assertEquals(Context.getLocationService().getLocation(1).getUuid(),
		    reloaded.getLocations().get(1).getLocationUuid());
	}
	
	@Test
	public void delete_shouldVoidScopeAndCommaSeparatedIdsAndValidateParameters() {
		UserRoleScopeDTO first = resource.save(buildValidScopeDto());
		UserRoleScopeDTO second = resource.save(buildValidScopeDto());
		UserRoleScopeDTO untouched = resource.save(buildValidScopeDto());
		
		MockHttpServletRequest longReasonRequest = new MockHttpServletRequest();
		assertThrows(IllegalRequestException.class,
		    () -> resource.delete(first, StringUtils.repeat("x", 251), contextFor(longReasonRequest)));
		
		MockHttpServletRequest badIdRequest = new MockHttpServletRequest();
		badIdRequest.setParameter("ids", StringUtils.repeat("x", 39));
		assertThrows(IllegalRequestException.class, () -> resource.delete(first, "ok", contextFor(badIdRequest)));
		
		MockHttpServletRequest validRequest = new MockHttpServletRequest();
		validRequest.setParameter("ids", second.getUuid() + ",nonexistent-uuid");
		resource.delete(first, "revoked", contextFor(validRequest));
		Context.flushSession();
		Context.clearSession();
		
		assertNull(resource.getByUniqueId(first.getUuid()));
		assertNull(resource.getByUniqueId(second.getUuid()));
		UserRoleScope voidedSecond = userRoleScopeService.getUserRoleScopeByUuid(second.getUuid());
		assertTrue(voidedSecond.getVoided());
		assertEquals("revoked", voidedSecond.getVoidReason());
		assertNotNull(resource.getByUniqueId(untouched.getUuid()));
	}
	
	@Test
	public void doSearch_shouldFilterByQueryLocationOperationTypeAndPaginate() {
		Location secondLocation = new Location();
		secondLocation.setName("Clinic Dispensary " + UUID.randomUUID());
		secondLocation = Context.getLocationService().saveLocation(secondLocation);
		
		UserRoleScopeDTO alice = resource
		        .save(buildValidScopeDto("Alpha", Context.getLocationService().getLocation(1), StockOperationType.RECEIPT));
		UserRoleScopeDTO bob = resource.save(buildValidScopeDto("Beta", secondLocation, StockOperationType.STOCK_ISSUE));
		Context.flushSession();
		
		MockHttpServletRequest byQuery = new MockHttpServletRequest();
		byQuery.setParameter("q", "alph");
		assertEquals(Collections.singletonList(alice.getUuid()), uuidsIn(resource.doSearch(contextFor(byQuery))));
		
		MockHttpServletRequest byLocation = new MockHttpServletRequest();
		byLocation.setParameter("locationUuid", secondLocation.getUuid());
		assertEquals(Collections.singletonList(bob.getUuid()), uuidsIn(resource.doSearch(contextFor(byLocation))));
		
		MockHttpServletRequest byOperation = new MockHttpServletRequest();
		byOperation.setParameter("operationType", StockOperationType.STOCK_ISSUE.getOperationType());
		assertEquals(Collections.singletonList(bob.getUuid()), uuidsIn(resource.doSearch(contextFor(byOperation))));
		
		MockHttpServletRequest unknownLocation = new MockHttpServletRequest();
		unknownLocation.setParameter("locationUuid", "missing-location");
		assertTrue(uuidsIn(resource.doSearch(contextFor(unknownLocation))).isEmpty());
		
		RequestContext page0 = contextFor(new MockHttpServletRequest());
		page0.setStartIndex(0);
		page0.setLimit(1);
		AlreadyPaged<UserRoleScopeDTO> page0Result = asPaged(resource.doSearch(page0));
		assertEquals(1, page0Result.getPageOfResults().size());
		assertEquals(2L, page0Result.getTotalCount());
		assertTrue(page0Result.hasMoreResults());
		
		RequestContext page1 = contextFor(new MockHttpServletRequest());
		page1.setStartIndex(1);
		page1.setLimit(1);
		AlreadyPaged<UserRoleScopeDTO> page1Result = asPaged(resource.doSearch(page1));
		assertEquals(1, page1Result.getPageOfResults().size());
		assertEquals(2L, page1Result.getTotalCount());
		assertFalse(page1Result.hasMoreResults());
		assertFalse(page0Result.getPageOfResults().get(0).getUuid().equals(page1Result.getPageOfResults().get(0).getUuid()));
		
		RequestContext limitOnly = contextFor(new MockHttpServletRequest());
		limitOnly.setLimit(1);
		AlreadyPaged<UserRoleScopeDTO> limitOnlyResult = asPaged(resource.doSearch(limitOnly));
		assertEquals(1, limitOnlyResult.getPageOfResults().size());
		assertEquals(2L, limitOnlyResult.getTotalCount());
		assertTrue(limitOnlyResult.hasMoreResults());
		
		RequestContext beyondEnd = contextFor(new MockHttpServletRequest());
		beyondEnd.setStartIndex(5);
		beyondEnd.setLimit(1);
		AlreadyPaged<UserRoleScopeDTO> beyondEndResult = asPaged(resource.doSearch(beyondEnd));
		assertTrue(beyondEndResult.getPageOfResults().isEmpty());
		assertEquals(2L, beyondEndResult.getTotalCount());
		assertFalse(beyondEndResult.hasMoreResults());
	}
	
	@Test
	public void save_shouldKeepTheOrderSentWhenAnUpdateAddsSeveralOperationTypes() {
		UserRoleScopeDTO scope = resource.save(buildValidScopeDto());
		Context.flushSession();
		Context.clearSession();
		List<String> sent = Arrays.stream(StockOperationType.values()).filter(type -> type != StockOperationType.ADJUSTMENT)
		        .map(StockOperationType::getOperationType).collect(Collectors.toList());
		scope.setOperationTypes(sent.stream().map(type -> {
			UserRoleScopeOperationTypeDTO dto = new UserRoleScopeOperationTypeDTO();
			dto.setOperationType(type);
			return dto;
		}).collect(Collectors.toList()));
		
		assertEquals(sent, resource.save(scope).getOperationTypes().stream()
		        .map(UserRoleScopeOperationTypeDTO::getOperationType).collect(Collectors.toList()));
	}
	
	@Test
	public void save_shouldSaveDatesRoleAndFlags() {
		Date from = OpenmrsUtil.firstSecondOfDay(new Date());
		UserRoleScopeDTO dto = buildValidScopeDto();
		dto.setPermanent(false);
		dto.setActiveFrom(from);
		dto.setActiveTo(DateUtils.addDays(from, 5));
		dto.getLocations().get(0).setEnableDescendants(true);
		
		UserRoleScopeDTO saved = resource.save(dto);
		assertTrue(saved.getEnabled());
		assertEquals(from, saved.getActiveFrom());
		assertEquals(dto.getActiveTo(), saved.getActiveTo());
		assertTrue(saved.getLocations().get(0).getEnableDescendants());
		
		saved.setRole("Anonymous");
		assertEquals("Anonymous", resource.save(saved).getRole());
	}
	
	@Test
	public void save_shouldAddBackWhatAnEarlierUpdateRemoved() {
		UserRoleScopeDTO scope = resource.save(buildValidScopeDto());
		List<UserRoleScopeLocationDTO> locations = scope.getLocations();
		List<UserRoleScopeOperationTypeDTO> operationTypes = scope.getOperationTypes();
		UserRoleScopeDTO other = buildValidScopeDto("Other", Context.getLocationService().getLocation(2),
		    StockOperationType.RECEIPT);
		scope.setLocations(other.getLocations());
		scope.setOperationTypes(other.getOperationTypes());
		scope = resource.save(scope);
		
		scope.setLocations(locations);
		scope.setOperationTypes(operationTypes);
		scope = resource.save(scope);
		assertEquals(1, scope.getLocations().size());
		assertEquals(locations.get(0).getLocationUuid(), scope.getLocations().get(0).getLocationUuid());
		assertEquals(1, scope.getOperationTypes().size());
		assertEquals(operationTypes.get(0).getOperationType(), scope.getOperationTypes().get(0).getOperationType());
	}
	
	@SuppressWarnings("unchecked")
	private AlreadyPaged<UserRoleScopeDTO> asPaged(PageableResult result) {
		return (AlreadyPaged<UserRoleScopeDTO>) result;
	}
	
	private RequestContext contextFor(MockHttpServletRequest request) {
		RequestContext context = new RequestContext();
		context.setRequest(request);
		return context;
	}
	
	@SuppressWarnings("unchecked")
	private List<String> uuidsIn(PageableResult result) {
		List<UserRoleScopeDTO> scopes = ((BasePageableResult<UserRoleScopeDTO>) result).getPageOfResults();
		List<String> uuids = new ArrayList<>();
		for (UserRoleScopeDTO scope : scopes) {
			uuids.add(scope.getUuid());
		}
		return uuids;
	}
}

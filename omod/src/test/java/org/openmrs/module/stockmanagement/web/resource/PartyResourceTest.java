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

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.LocationTag;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.LocationService;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.StockLocationTags;
import org.openmrs.module.stockmanagement.api.PartyService;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.StockSourceService;
import org.openmrs.module.stockmanagement.api.dto.PartyDTO;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.module.webservices.rest.web.resource.impl.BasePageableResult;
import org.openmrs.module.webservices.rest.web.response.ResourceDoesNotSupportOperationException;
import org.openmrs.web.test.jupiter.BaseModuleWebContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;

public class PartyResourceTest extends BaseModuleWebContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	@Autowired
	private PartyService partyService;
	
	@Autowired
	private StockSourceService stockSourceService;
	
	private final PartyResource resource = new PartyResource();
	
	@Test
	@SuppressWarnings("unchecked")
	public void doGetAllAndSearch_shouldCreateMissingLocationPartiesAndMapDTOFields() {
		LocationService locationService = Context.getLocationService();
		LocationTag tag = locationService.getLocationTagByName(StockLocationTags.MAIN_STORE_LOCATION_TAG);
		if (tag == null) {
			tag = locationService.saveLocationTag(new LocationTag(StockLocationTags.MAIN_STORE_LOCATION_TAG, "Main Store"));
		}
		Location newLocation = new Location();
		newLocation.setName("REST Store " + UUID.randomUUID());
		newLocation.addTag(tag);
		newLocation = locationService.saveLocation(newLocation);
		
		StockSource stockSource = new StockSource();
		stockSource.setName("REST Vendor " + UUID.randomUUID());
		stockSource.setAcronym("RVND");
		stockSource.setSourceType(Context.getConceptService().getConcept(3));
		stockSource = stockSourceService.saveStockSource(stockSource);
		
		Context.flushSession();
		Context.clearSession();
		
		PageableResult allResult = resource.doGetAll(contextFor(new MockHttpServletRequest()));
		List<PartyDTO> dtos = ((BasePageableResult<PartyDTO>) allResult).getPageOfResults();
		
		final String locationUuid = newLocation.getUuid();
		PartyDTO locationDto = dtos.stream().filter(d -> locationUuid.equals(d.getLocationUuid())).findFirst().orElse(null);
		assertNotNull(locationDto);
		assertEquals(newLocation.getName(), locationDto.getName());
		assertNull(locationDto.getAcronym());
		assertEquals(Collections.singletonList(StockLocationTags.MAIN_STORE_LOCATION_TAG), locationDto.getTags());
		assertNotNull(partyService.getPartyByLocation(newLocation));
		
		final String stockSourceUuid = stockSource.getUuid();
		PartyDTO sourceDto = dtos.stream().filter(d -> stockSourceUuid.equals(d.getStockSourceUuid())).findFirst()
		        .orElse(null);
		assertNotNull(sourceDto);
		assertEquals(stockSource.getName(), sourceDto.getName());
		assertEquals("RVND", sourceDto.getAcronym());
		assertTrue(sourceDto.getTags().isEmpty());
		
		PageableResult searchResult = resource.doSearch(contextFor(new MockHttpServletRequest()));
		assertEquals(dtos.size(), ((BasePageableResult<PartyDTO>) searchResult).getPageOfResults().size());
	}
	
	@Test
	public void doGetAll_shouldEnforcePartyReadPrivilege() throws Exception {
		loginWithOnly(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS);
		assertThrows(APIAuthenticationException.class, () -> resource.doGetAll(contextFor(new MockHttpServletRequest())));
		
		loginWithOnly(Privileges.TASK_STOCKMANAGEMENT_PARTY_READ);
		assertNotNull(resource.doGetAll(contextFor(new MockHttpServletRequest())));
	}
	
	@Test
	public void writeOperations_shouldThrowUnsupportedExceptionAndLeavePersistedPartyUnchanged() {
		Location location = new Location();
		location.setName("Immutable Via Rest " + UUID.randomUUID());
		location = Context.getLocationService().saveLocation(location);
		Party persisted = partyService.getOrCreatePartyByLocation(location);
		Context.flushSession();
		
		PartyDTO modifiedDto = resource.newDelegate();
		modifiedDto.setUuid(persisted.getUuid());
		modifiedDto.setName("Mutated Name");
		RequestContext context = contextFor(new MockHttpServletRequest());
		
		assertThrows(ResourceDoesNotSupportOperationException.class, () -> resource.getByUniqueId(persisted.getUuid()));
		assertThrows(ResourceDoesNotSupportOperationException.class, () -> resource.save(modifiedDto));
		assertThrows(ResourceDoesNotSupportOperationException.class, () -> resource.delete(modifiedDto, "delete", context));
		assertThrows(ResourceDoesNotSupportOperationException.class, () -> resource.purge(modifiedDto, context));
		
		Context.flushSession();
		Context.clearSession();
		Party reloaded = partyService.getParty(persisted.getId());
		assertNotNull(reloaded);
		assertFalse(reloaded.getVoided());
		assertEquals(location.getName(), reloaded.getLocation().getName());
	}
	
	private RequestContext contextFor(MockHttpServletRequest request) {
		RequestContext context = new RequestContext();
		context.setRequest(request);
		return context;
	}
	
	private void loginWithOnly(String... privilegeNames) throws Exception {
		Context.logout();
		authenticate();
		UserService userService = Context.getUserService();
		Role role = new Role("REST role " + UUID.randomUUID().toString().substring(0, 8), "Test role");
		for (String privilegeName : privilegeNames) {
			Privilege privilege = userService.getPrivilege(privilegeName);
			if (privilege == null) {
				privilege = userService.savePrivilege(new Privilege(privilegeName, privilegeName));
			}
			role.addPrivilege(privilege);
		}
		userService.saveRole(role);
		
		Person person = new Person();
		person.addName(new PersonName("Test", null, "User"));
		person.setGender("F");
		User user = new User(Context.getPersonService().savePerson(person));
		user.setUsername("partyrest_" + UUID.randomUUID().toString().substring(0, 6));
		user.addRole(role);
		userService.createUser(user, PASSWORD);
		Context.flushSession();
		
		Context.logout();
		Context.authenticate(user.getUsername(), PASSWORD);
	}
}

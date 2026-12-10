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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collections;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Concept;
import org.openmrs.Location;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.StockLocationTags;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.PartySearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Stock operations, stock item inventory, reports, and stock source management look up parties as a
 * step in their own work, so users holding those area privileges can perform their required party
 * lookups without holding the general party read privilege.
 */
public class PartyLookupPrivilegeTest extends BaseModuleContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	@Autowired
	private PartyService partyService;
	
	@Autowired
	private StockSourceService stockSourceService;
	
	private Location location;
	
	private Location locationWithoutParty;
	
	private Concept sourceTypeConcept;
	
	private Party party;
	
	@BeforeEach
	public void setup() {
		location = new Location();
		location.setName("Lookup Location " + UUID.randomUUID());
		location = Context.getLocationService().saveLocation(location);
		party = partyService.getOrCreatePartyByLocation(location);
		
		locationWithoutParty = new Location();
		locationWithoutParty.setName("Dispensing Room " + UUID.randomUUID());
		locationWithoutParty = Context.getLocationService().saveLocation(locationWithoutParty);
		
		sourceTypeConcept = Context.getConceptService().getConcept(3);
		Context.flushSession();
		Context.clearSession();
	}
	
	@Test
	public void stockSourceMutator_shouldCreatePartyWhenSavingStockSourceWithoutPartyReadPrivilege() {
		loginWithOnly(Privileges.TASK_STOCKMANAGEMENT_STOCKSOURCES_MUTATE);
		
		StockSource stockSource = new StockSource();
		stockSource.setName("Vendor " + UUID.randomUUID());
		stockSource.setAcronym("VND");
		stockSource.setSourceType(sourceTypeConcept);
		StockSource saved = stockSourceService.saveStockSource(stockSource);
		
		assertNotNull(partyService.getPartyByStockSource(saved));
	}
	
	@Test
	public void dispensingUser_shouldLookupOrCreateLocationAndDispensingPartiesWithoutPartyReadPrivilege() {
		loginWithOnly(Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE);
		
		assertNotNull(partyService.getOrCreatePartyByLocation(locationWithoutParty));
		assertEquals(party.getId(), partyService.getPartyByUuid(party.getUuid()).getId());
		assertEquals(party.getId(), partyService.getPartyByLocation(location).getId());
		assertNotNull(partyService.getDispensingLocationParties(location));
		assertNotNull(partyService.getMainPharmacyParties());
		assertThrows(APIAuthenticationException.class, () -> partyService.getAllParties());
	}
	
	@Test
	public void reportingUser_shouldQueryLocationAndStockHoldingPartiesWithoutPartyReadPrivilege() {
		loginWithOnly(Privileges.APP_STOCKMANAGEMENT_REPORTS);
		
		assertNotNull(partyService.getParties(PartySearch.builder().build()));
		assertNotNull(partyService.getLocationParties(location));
		assertNotNull(partyService.getStockHoldingParties());
		assertNotNull(
		    partyService.getPartiesByLocationTags(Collections.singletonList(StockLocationTags.MAIN_STORE_LOCATION_TAG)));
		assertThrows(APIAuthenticationException.class, () -> partyService.saveParty(party));
	}
	
	private void loginWithOnly(String... privilegeNames) {
		UserService userService = Context.getUserService();
		Role role = new Role("Lookup role " + UUID.randomUUID().toString().substring(0, 8), "Test role");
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
		user.setUsername("partylookup_" + UUID.randomUUID().toString().substring(0, 6));
		user.addRole(role);
		userService.createUser(user, PASSWORD);
		Context.flushSession();
		
		Context.logout();
		Context.authenticate(user.getUsername(), PASSWORD);
	}
}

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
import org.openmrs.module.stockmanagement.StockLocationTags;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.PartySearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class PartyServicePrivilegeTest extends BaseModuleContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	@Autowired
	private PartyService partyService;
	
	@Autowired
	private StockSourceService stockSourceService;
	
	private Location location;
	
	private StockSource stockSource;
	
	private Party locationParty;
	
	@BeforeEach
	public void setupFixtures() {
		location = new Location();
		location.setName("Privilege Test Location " + UUID.randomUUID());
		location = Context.getLocationService().saveLocation(location);
		locationParty = partyService.getOrCreatePartyByLocation(location);
		
		stockSource = new StockSource();
		stockSource.setName("Privilege Test Source " + UUID.randomUUID());
		stockSource.setAcronym("PTS");
		stockSource.setSourceType(Context.getConceptService().getConcept(3));
		stockSource = stockSourceService.saveStockSource(stockSource);
		Context.flushSession();
		Context.clearSession();
	}
	
	@Test
	public void shouldLetAUserWithOnlyPartyReadPrivilegeQueryButNotMutateParties() {
		loginWithOnly("partyreader", Privileges.TASK_STOCKMANAGEMENT_PARTY_READ);
		
		assertAllowed(() -> partyService.getParty(locationParty.getId()));
		assertAllowed(() -> partyService.getPartyByUuid(locationParty.getUuid()));
		assertAllowed(() -> partyService.getPartyByLocation(location));
		assertAllowed(() -> partyService.getOrCreatePartyByLocation(location));
		assertAllowed(() -> partyService.getPartyByStockSource(stockSource));
		assertAllowed(() -> partyService.getParties(PartySearch.builder().build()));
		assertAllowed(() -> partyService.getPartyCount(PartySearch.builder().build()));
		assertAllowed(() -> partyService.getAllParties());
		assertAllowed(() -> partyService.getLocationParties(location));
		assertAllowed(() -> partyService
		        .getPartiesByLocationTags(Collections.singletonList(StockLocationTags.MAIN_STORE_LOCATION_TAG)));
		assertAllowed(() -> partyService.getStockHoldingParties());
		assertAllowed(() -> partyService.getDispensingLocationParties(location));
		assertAllowed(() -> partyService.getMainPharmacyParties());
		assertRefused(() -> partyService.saveParty(locationParty));
		assertRefused(() -> partyService.voidParty(locationParty, "Closed"));
	}
	
	@Test
	public void shouldLetAUserWithOnlyStockSourceMutatePrivilegeSaveAndVoidPartiesButNotReadGeneralParties() {
		loginWithOnly("partystocksourcemutator", Privileges.TASK_STOCKMANAGEMENT_STOCKSOURCES_MUTATE);
		
		Party stockSourceParty = partyService.getPartyByStockSource(stockSource);
		assertAllowed(() -> partyService.saveParty(stockSourceParty));
		assertAllowed(() -> partyService.voidParty(stockSourceParty, "Closed"));
		assertRefused(() -> partyService.getParty(locationParty.getId()));
		assertRefused(() -> partyService.getPartyByUuid(locationParty.getUuid()));
		assertRefused(() -> partyService.getPartyByLocation(location));
		assertRefused(() -> partyService.getOrCreatePartyByLocation(location));
		assertRefused(() -> partyService.getParties(PartySearch.builder().build()));
		assertRefused(() -> partyService.getPartyCount(PartySearch.builder().build()));
		assertRefused(() -> partyService.getAllParties());
		assertRefused(() -> partyService.getLocationParties(location));
		assertRefused(() -> partyService
		        .getPartiesByLocationTags(Collections.singletonList(StockLocationTags.MAIN_STORE_LOCATION_TAG)));
		assertRefused(() -> partyService.getStockHoldingParties());
		assertRefused(() -> partyService.getDispensingLocationParties(location));
		assertRefused(() -> partyService.getMainPharmacyParties());
	}
	
	@Test
	public void shouldRefuseUnprivilegedUserForAllPartyServiceMethods() {
		loginWithOnly("noprivuser");
		
		assertRefused(() -> partyService.getParty(locationParty.getId()));
		assertRefused(() -> partyService.getPartyByUuid(locationParty.getUuid()));
		assertRefused(() -> partyService.getPartyByLocation(location));
		assertRefused(() -> partyService.getOrCreatePartyByLocation(location));
		assertRefused(() -> partyService.getPartyByStockSource(stockSource));
		assertRefused(() -> partyService.getParties(PartySearch.builder().build()));
		assertRefused(() -> partyService.getPartyCount(PartySearch.builder().build()));
		assertRefused(() -> partyService.getAllParties());
		assertRefused(() -> partyService.getLocationParties(location));
		assertRefused(() -> partyService
		        .getPartiesByLocationTags(Collections.singletonList(StockLocationTags.MAIN_STORE_LOCATION_TAG)));
		assertRefused(() -> partyService.getStockHoldingParties());
		assertRefused(() -> partyService.getDispensingLocationParties(location));
		assertRefused(() -> partyService.getMainPharmacyParties());
		assertRefused(() -> partyService.saveParty(locationParty));
		assertRefused(() -> partyService.voidParty(locationParty, "Closed"));
	}
	
	private void assertAllowed(Executable call) {
		assertDoesNotThrow(call);
	}
	
	private void assertRefused(Executable call) {
		assertThrows(APIAuthenticationException.class, call);
	}
	
	private void loginWithOnly(String username, String... privilegeNames) {
		UserService userService = Context.getUserService();
		Role role = new Role("Party role " + UUID.randomUUID().toString().substring(0, 8), "Test role");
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
		user.setUsername(username + "_" + UUID.randomUUID().toString().substring(0, 6));
		user.addRole(role);
		userService.createUser(user, PASSWORD);
		Context.flushSession();
		
		Context.logout();
		Context.authenticate(user.getUsername(), PASSWORD);
	}
}

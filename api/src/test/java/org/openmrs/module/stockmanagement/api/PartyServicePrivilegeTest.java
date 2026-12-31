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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class PartyServicePrivilegeTest extends BaseModuleContextSensitiveTest {
	
	private static final String TEST_DATA = "org/openmrs/module/stockmanagement/api/PartyTestData.xml";
	
	private static final String PARTY_UUID = "60000000-0000-0000-0000-000000000001";
	
	@Autowired
	private PartyService partyService;
	
	@Autowired
	private StockSourceDAO stockSourceDAO;
	
	private Location location;
	
	private Location locationWithoutParty;
	
	private StockSource stockSource;
	
	private StockSource stockSourceWithoutParty;
	
	@BeforeEach
	public void setup() {
		executeDataSet(TEST_DATA);
		location = Context.getLocationService().getLocationByUuid("8d6c993e-c2cc-11de-8d13-0010c6dffd0f");
		locationWithoutParty = Context.getLocationService().getLocationByUuid("9356400c-a5a2-4532-8f2b-2361b3446eb8");
		stockSource = stockSourceDAO.getStockSourceByUuid("50000000-0000-0000-0000-000000000001");
		stockSourceWithoutParty = stockSourceDAO.getStockSourceByUuid("50000000-0000-0000-0000-000000000002");
		Context.logout();
	}
	
	@Test
	public void shouldLetAUserWithThePartyPrivilegeLookUpAParty() {
		Context.authenticate("partyreader", "test");
		
		assertDoesNotThrow(() -> partyService.getPartyByUuid(PARTY_UUID));
		assertDoesNotThrow(() -> partyService.getPartyByLocation(location));
		assertDoesNotThrow(() -> partyService.getPartyByStockSource(stockSource));
		assertDoesNotThrow(() -> partyService.getPartiesByLocationAndDescendants(location));
	}
	
	@Test
	public void shouldLetAUserWithTheStockItemsPrivilegeLookUpAParty() {
		Context.authenticate("stockitemuser", "test");
		
		assertDoesNotThrow(() -> partyService.getPartyByUuid(PARTY_UUID));
		assertDoesNotThrow(() -> partyService.getPartyByLocation(location));
		assertDoesNotThrow(() -> partyService.getPartyByStockSource(stockSource));
		assertDoesNotThrow(() -> partyService.getPartiesByLocationAndDescendants(location));
	}
	
	@Test
	public void shouldLetAUserWithTheStockOperationsPrivilegeLookUpAParty() {
		Context.authenticate("operationsviewer", "test");
		
		assertDoesNotThrow(() -> partyService.getPartyByUuid(PARTY_UUID));
		assertDoesNotThrow(() -> partyService.getPartyByLocation(location));
		assertDoesNotThrow(() -> partyService.getPartyByStockSource(stockSource));
		assertDoesNotThrow(() -> partyService.getPartiesByLocationAndDescendants(location));
	}
	
	@Test
	public void shouldLetAUserWithTheStockOperationsMutatePrivilegeLookUpAParty() {
		Context.authenticate("operationseditor", "test");
		
		assertDoesNotThrow(() -> partyService.getPartyByUuid(PARTY_UUID));
		assertDoesNotThrow(() -> partyService.getPartyByLocation(location));
		assertDoesNotThrow(() -> partyService.getPartyByStockSource(stockSource));
		assertDoesNotThrow(() -> partyService.getPartiesByLocationAndDescendants(location));
	}
	
	@Test
	public void shouldRefuseAPartyLookUpToAUserWithNoneOfTheFourPrivileges() {
		Context.authenticate("userwithoutprivileges", "test");
		
		assertThrows(APIAuthenticationException.class, () -> partyService.getPartyByUuid(PARTY_UUID));
		assertThrows(APIAuthenticationException.class, () -> partyService.getPartyByLocation(location));
		assertThrows(APIAuthenticationException.class, () -> partyService.getPartyByStockSource(stockSource));
		assertThrows(APIAuthenticationException.class, () -> partyService.getPartiesByLocationAndDescendants(location));
	}
	
	@Test
	public void shouldNotRequireAPrivilegeToGetOrCreateAParty() {
		Context.authenticate("userwithoutprivileges", "test");
		
		assertDoesNotThrow(() -> partyService.getOrCreateParty(locationWithoutParty));
		assertDoesNotThrow(() -> partyService.getOrCreateParty(stockSourceWithoutParty));
	}
	
	@Test
	public void shouldRequireThePartyPrivilegeToListEveryPartyOrGetOneById() {
		Context.authenticate("stockitemuser", "test");
		
		assertThrows(APIAuthenticationException.class, () -> partyService.getParty(1));
		assertThrows(APIAuthenticationException.class, () -> partyService.getAllParties());
	}
	
	@Test
	public void shouldLetAUserWithThePartyPrivilegeListEveryPartyAndGetOneById() {
		Context.authenticate("partyreader", "test");
		
		assertDoesNotThrow(() -> partyService.getParty(1));
		assertDoesNotThrow(() -> partyService.getAllParties());
	}
}

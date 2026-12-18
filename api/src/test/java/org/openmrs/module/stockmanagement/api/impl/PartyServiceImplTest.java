/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.PartyService;
import org.openmrs.module.stockmanagement.api.db.PartyDAO;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class PartyServiceImplTest extends BaseModuleContextSensitiveTest {
	
	private static final String TEST_DATA = "org/openmrs/module/stockmanagement/api/PartyTestData.xml";
	
	@Autowired
	private PartyService partyService;
	
	@Autowired
	private PartyDAO partyDAO;
	
	@Autowired
	private StockSourceDAO stockSourceDAO;
	
	private Location location;
	
	private Location locationWithoutParty;
	
	private Location retiredLocationWithoutParty;
	
	private StockSource stockSource;
	
	private StockSource stockSourceWithoutParty;
	
	private Party partyOfLocation;
	
	private Party partyOfStockSource;
	
	private Party partyOfLocationBelow;
	
	private Party partyOfLocationTwoLevelsBelow;
	
	@BeforeEach
	public void setup() {
		executeDataSet(TEST_DATA);
		location = Context.getLocationService().getLocationByUuid("8d6c993e-c2cc-11de-8d13-0010c6dffd0f");
		locationWithoutParty = Context.getLocationService().getLocationByUuid("9356400c-a5a2-4532-8f2b-2361b3446eb8");
		retiredLocationWithoutParty = Context.getLocationService().getLocationByUuid("167ce20c-4785-4285-9119-d197268f7f4a");
		stockSource = stockSourceDAO.getStockSourceByUuid("50000000-0000-0000-0000-000000000001");
		stockSourceWithoutParty = stockSourceDAO.getStockSourceByUuid("50000000-0000-0000-0000-000000000002");
		partyOfLocation = partyDAO.getPartyByUuid("60000000-0000-0000-0000-000000000001");
		partyOfStockSource = partyDAO.getPartyByUuid("60000000-0000-0000-0000-000000000002");
		partyOfLocationBelow = partyDAO.getPartyByUuid("60000000-0000-0000-0000-000000000004");
		partyOfLocationTwoLevelsBelow = partyDAO.getPartyByUuid("60000000-0000-0000-0000-000000000005");
	}
	
	@Test
	public void getOrCreateParty_shouldReturnTheExistingPartyOfALocation() {
		assertEquals(partyOfLocation, partyService.getOrCreateParty(location));
	}
	
	@Test
	public void getOrCreateParty_shouldCreateThePartyOfALocationOnlyOnce() {
		assertNull(partyDAO.getPartyByLocation(locationWithoutParty));
		
		Party created = partyService.getOrCreateParty(locationWithoutParty);
		
		assertNotNull(created.getId());
		assertEquals(locationWithoutParty, created.getLocation());
		assertNull(created.getStockSource());
		assertEquals(created, partyService.getOrCreateParty(locationWithoutParty));
	}
	
	@Test
	public void getOrCreateParty_shouldReturnTheExistingPartyOfAStockSource() {
		assertEquals(partyOfStockSource, partyService.getOrCreateParty(stockSource));
	}
	
	@Test
	public void getOrCreateParty_shouldCreateThePartyOfAStockSourceOnlyOnce() {
		assertNull(partyDAO.getPartyByStockSource(stockSourceWithoutParty));
		
		Party created = partyService.getOrCreateParty(stockSourceWithoutParty);
		
		assertNotNull(created.getId());
		assertEquals(stockSourceWithoutParty, created.getStockSource());
		assertNull(created.getLocation());
		assertEquals(created, partyService.getOrCreateParty(stockSourceWithoutParty));
	}
	
	@Test
	public void getAllParties_shouldCreateThePartyOfEveryLocationThatHasNoneAndLeaveOutVoidedParties() {
		List<Party> parties = partyService.getAllParties();
		
		Party created = partyDAO.getPartyByLocation(locationWithoutParty);
		Party createdForRetiredLocation = partyDAO.getPartyByLocation(retiredLocationWithoutParty);
		assertNotNull(created);
		assertNotNull(createdForRetiredLocation);
		assertEquals(new HashSet<>(Arrays.asList(partyOfLocation, partyOfStockSource, partyOfLocationBelow,
		    partyOfLocationTwoLevelsBelow, created, createdForRetiredLocation)), new HashSet<>(parties));
	}
	
	@Test
	public void getPartiesByLocationAndDescendants_shouldReturnThePartiesOfTheLocationAndEveryLocationBelowIt() {
		assertEquals(new HashSet<>(Arrays.asList(partyOfLocation, partyOfLocationBelow, partyOfLocationTwoLevelsBelow)),
		    new HashSet<>(partyService.getPartiesByLocationAndDescendants(location)));
	}
}

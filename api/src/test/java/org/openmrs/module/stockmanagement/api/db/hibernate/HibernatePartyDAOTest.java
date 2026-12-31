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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.db.PartyDAO;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.PartySearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class HibernatePartyDAOTest extends BaseModuleContextSensitiveTest {
	
	private static final String TEST_DATA = "org/openmrs/module/stockmanagement/api/PartyTestData.xml";
	
	@Autowired
	private PartyDAO dao;
	
	@Autowired
	private StockSourceDAO stockSourceDAO;
	
	private Location location;
	
	private Location locationWithoutParty;
	
	private Location retiredLocationWithoutParty;
	
	private Location locationOfVoidedParty;
	
	private StockSource stockSource;
	
	private StockSource stockSourceWithoutParty;
	
	private Party partyOfLocation;
	
	private Party partyOfStockSource;
	
	private Party partyOfLocationBelow;
	
	private Party partyOfLocationTwoLevelsBelow;
	
	private Party voidedParty;
	
	private Party partyOfRetiredLocationBelow;
	
	@BeforeEach
	public void setup() {
		executeDataSet(TEST_DATA);
		location = Context.getLocationService().getLocationByUuid("8d6c993e-c2cc-11de-8d13-0010c6dffd0f");
		locationWithoutParty = Context.getLocationService().getLocationByUuid("9356400c-a5a2-4532-8f2b-2361b3446eb8");
		retiredLocationWithoutParty = Context.getLocationService().getLocationByUuid("167ce20c-4785-4285-9119-d197268f7f4a");
		locationOfVoidedParty = Context.getLocationService().getLocationByUuid("90000000-0000-0000-0000-000000000102");
		stockSource = stockSourceDAO.getStockSourceByUuid("50000000-0000-0000-0000-000000000001");
		stockSourceWithoutParty = stockSourceDAO.getStockSourceByUuid("50000000-0000-0000-0000-000000000002");
		partyOfLocation = dao.getPartyByUuid("60000000-0000-0000-0000-000000000001");
		partyOfStockSource = dao.getPartyByUuid("60000000-0000-0000-0000-000000000002");
		partyOfLocationBelow = dao.getPartyByUuid("60000000-0000-0000-0000-000000000004");
		partyOfLocationTwoLevelsBelow = dao.getPartyByUuid("60000000-0000-0000-0000-000000000005");
		voidedParty = dao.getPartyByUuid("60000000-0000-0000-0000-000000000003");
		partyOfRetiredLocationBelow = dao.getPartyByUuid("60000000-0000-0000-0000-000000000006");
	}
	
	@Test
	public void getPartyByLocation_shouldReturnThePartyOfTheLocation() {
		assertEquals(partyOfLocation, dao.getPartyByLocation(location));
		assertNull(dao.getPartyByLocation(locationWithoutParty));
	}
	
	@Test
	public void getPartyByStockSource_shouldReturnThePartyOfTheStockSource() {
		assertEquals(partyOfStockSource, dao.getPartyByStockSource(stockSource));
		assertNull(dao.getPartyByStockSource(stockSourceWithoutParty));
	}
	
	@Test
	public void getAllParties_shouldLeaveOutVoidedParties() {
		assertEquals(new HashSet<>(Arrays.asList(partyOfLocation, partyOfStockSource, partyOfLocationBelow,
		    partyOfLocationTwoLevelsBelow, partyOfRetiredLocationBelow)), new HashSet<>(dao.getAllParties()));
	}
	
	@Test
	public void getParties_shouldReturnThePartiesOfTheLocationsWithoutVoidedOnes() {
		PartySearch search = PartySearch.builder()
		        .locations(Arrays.asList(location, locationWithoutParty, locationOfVoidedParty)).build();
		
		assertEquals(Collections.singletonList(partyOfLocation), dao.getParties(search));
	}
	
	@Test
	public void getParties_shouldIncludeThePartiesOfEveryLocationBelowIncludingRetiredOnesWhenAsked() {
		PartySearch search = PartySearch.builder().locations(Collections.singletonList(location))
		        .includeDescendantLocations(true).build();
		
		assertEquals(new HashSet<>(Arrays.asList(partyOfLocation, partyOfLocationBelow, partyOfLocationTwoLevelsBelow,
		    partyOfRetiredLocationBelow)), new HashSet<>(dao.getParties(search)));
	}
	
	@Test
	public void getParties_shouldReturnThePartiesOfLocationsWithAnyOfTheTags() {
		PartySearch search = PartySearch.builder().locationTags(Arrays.asList("Main Store", "Main Pharmacy")).build();
		
		assertEquals(new HashSet<>(Arrays.asList(partyOfLocation, partyOfLocationBelow)),
		    new HashSet<>(dao.getParties(search)));
	}
	
	@Test
	public void getParties_shouldLeaveOutVoidedPartiesAndRetiredLocationsWhenSearchingByTag() {
		PartySearch search = PartySearch.builder().locationTags(Collections.singletonList("Dispensary")).build();
		
		assertEquals(Collections.singletonList(partyOfLocationTwoLevelsBelow), dao.getParties(search));
	}
	
	@Test
	public void getParties_shouldReturnOnlyTaggedLocationsAtOrBelowTheLocation() {
		PartySearch search = PartySearch.builder().locations(Collections.singletonList(partyOfLocationBelow.getLocation()))
		        .includeDescendantLocations(true).locationTags(Arrays.asList("Main Store", "Dispensary")).build();
		
		assertEquals(Collections.singletonList(partyOfLocationTwoLevelsBelow), dao.getParties(search));
	}
	
	@Test
	public void getParties_shouldReturnThePartiesWithTheIdsWithoutVoidedOnes() {
		PartySearch search = PartySearch.builder()
		        .ids(Arrays.asList(partyOfLocation.getId(), voidedParty.getId(), partyOfLocationBelow.getId())).build();
		
		assertEquals(new HashSet<>(Arrays.asList(partyOfLocation, partyOfLocationBelow)),
		    new HashSet<>(dao.getParties(search)));
	}
	
	@Test
	public void getParties_shouldReturnNothingForASearchWithNoCriteria() {
		assertEquals(Collections.emptyList(), dao.getParties(PartySearch.builder().build()));
	}
	
	@Test
	public void getParties_shouldReturnNothingForAnEmptyCriterion() {
		assertEquals(Collections.emptyList(),
		    dao.getParties(PartySearch.builder().locations(Collections.emptyList()).build()));
		assertEquals(Collections.emptyList(),
		    dao.getParties(PartySearch.builder().locationTags(Collections.emptyList()).build()));
		assertEquals(Collections.emptyList(), dao.getParties(PartySearch.builder().ids(Collections.emptyList()).build()));
	}
	
	@Test
	public void getLocationsWithoutParty_shouldReturnLocationsThatHaveNoPartyAtAllIncludingRetiredOnes() {
		assertEquals(new HashSet<>(Arrays.asList(locationWithoutParty, retiredLocationWithoutParty)),
		    new HashSet<>(dao.getLocationsWithoutParty()));
	}
}

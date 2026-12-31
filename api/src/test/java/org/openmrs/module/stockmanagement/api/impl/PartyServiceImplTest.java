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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.PartyService;
import org.openmrs.module.stockmanagement.api.db.PartyDAO;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class PartyServiceImplTest extends BaseModuleContextSensitiveTest {
	
	private static final String TEST_DATA = "org/openmrs/module/stockmanagement/api/PartyTestData.xml";
	
	@Autowired
	private PartyService partyService;
	
	@Autowired
	private PartyDAO partyDAO;
	
	private Location location;
	
	private Location locationWithoutParty;
	
	private Location retiredLocationWithoutParty;
	
	private Party partyOfLocation;
	
	@BeforeEach
	public void setup() {
		executeDataSet(TEST_DATA);
		location = Context.getLocationService().getLocationByUuid("8d6c993e-c2cc-11de-8d13-0010c6dffd0f");
		locationWithoutParty = Context.getLocationService().getLocationByUuid("9356400c-a5a2-4532-8f2b-2361b3446eb8");
		retiredLocationWithoutParty = Context.getLocationService().getLocationByUuid("167ce20c-4785-4285-9119-d197268f7f4a");
		partyOfLocation = partyDAO.getPartyByUuid("60000000-0000-0000-0000-000000000001");
	}
	
	@Test
	public void createMissingParties_shouldCreateThePartyOfEveryLocationThatHasNone() {
		partyService.createMissingParties();
		
		Party created = partyDAO.getPartyByLocation(locationWithoutParty);
		assertNotNull(created);
		assertNull(created.getStockSource());
		assertNotNull(partyDAO.getPartyByLocation(retiredLocationWithoutParty));
	}
	
	@Test
	public void createMissingParties_shouldLeaveALocationThatHasAPartyAlone() {
		partyService.createMissingParties();
		
		assertEquals(partyOfLocation, partyDAO.getPartyByLocation(location));
	}
	
	@Test
	public void getAllParties_shouldNotCreateParties() {
		partyService.getAllParties();
		
		assertNull(partyDAO.getPartyByLocation(locationWithoutParty));
	}
}

/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.advice;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Location;
import org.openmrs.api.LocationService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.db.PartyDAO;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class LocationPartyAdviceTest extends BaseModuleContextSensitiveTest {
	
	private static final String TEST_DATA = "org/openmrs/module/stockmanagement/api/PartyTestData.xml";
	
	@Autowired
	private PartyDAO partyDAO;
	
	private LocationService locationService;
	
	private Location locationWithoutParty;
	
	private LocationPartyAdvice advice;
	
	@BeforeEach
	public void setup() {
		executeDataSet(TEST_DATA);
		locationService = Context.getLocationService();
		locationWithoutParty = locationService.getLocationByUuid("9356400c-a5a2-4532-8f2b-2361b3446eb8");
		advice = new LocationPartyAdvice();
	}
	
	@Test
	public void afterReturning_shouldCreateThePartyOfASavedLocation() throws Exception {
		advice.afterReturning(locationWithoutParty, LocationService.class.getMethod("saveLocation", Location.class),
		    new Object[] { locationWithoutParty }, locationService);
		
		assertNotNull(partyDAO.getPartyByLocation(locationWithoutParty));
	}
	
	@Test
	public void afterReturning_shouldDoNothingForOtherLocationServiceMethods() throws Exception {
		advice.afterReturning(locationWithoutParty, LocationService.class.getMethod("getLocation", Integer.class),
		    new Object[] { locationWithoutParty.getLocationId() }, locationService);
		
		assertNull(partyDAO.getPartyByLocation(locationWithoutParty));
	}
}

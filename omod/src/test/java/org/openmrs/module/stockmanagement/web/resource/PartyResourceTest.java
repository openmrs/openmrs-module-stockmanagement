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
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.module.stockmanagement.api.dto.PartyDTO;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.resource.impl.AlreadyPaged;
import org.openmrs.web.test.jupiter.BaseModuleWebContextSensitiveTest;
import org.springframework.mock.web.MockHttpServletRequest;

public class PartyResourceTest extends BaseModuleWebContextSensitiveTest {
	
	private static final String TEST_DATA = "org/openmrs/module/stockmanagement/web/resource/PartyResourceTestData.xml";
	
	private static final String PARTY_OF_LOCATION_UUID = "60000000-0000-0000-0000-000000000001";
	
	private static final String PARTY_OF_STOCK_SOURCE_UUID = "60000000-0000-0000-0000-000000000002";
	
	private final PartyResource resource = new PartyResource();
	
	private RequestContext context;
	
	@BeforeEach
	public void setup() throws Exception {
		initializeInMemoryDatabase();
		executeDataSet(TEST_DATA);
		context = new RequestContext();
		context.setRequest(new MockHttpServletRequest());
	}
	
	@Test
	@SuppressWarnings("unchecked")
	public void doGetAll_shouldDescribeThePartyOfALocationByTheLocation() {
		List<PartyDTO> parties = ((AlreadyPaged<PartyDTO>) resource.doGetAll(context)).getPageOfResults();
		
		PartyDTO party = parties.stream().filter(p -> PARTY_OF_LOCATION_UUID.equals(p.getUuid())).findFirst().get();
		
		assertEquals("Xanadu Store", party.getName());
		assertEquals("90000000-0000-0000-0000-000000000100", party.getLocationUuid());
		assertEquals(Collections.singletonList("Main Store"), party.getTags());
		assertNull(party.getStockSourceUuid());
		assertNull(party.getAcronym());
	}
	
	@Test
	@SuppressWarnings("unchecked")
	public void doGetAll_shouldDescribeThePartyOfAStockSourceByTheStockSource() {
		List<PartyDTO> parties = ((AlreadyPaged<PartyDTO>) resource.doGetAll(context)).getPageOfResults();
		
		PartyDTO party = parties.stream().filter(p -> PARTY_OF_STOCK_SOURCE_UUID.equals(p.getUuid())).findFirst().get();
		
		assertEquals("Medical Stores", party.getName());
		assertEquals("NMS", party.getAcronym());
		assertEquals("50000000-0000-0000-0000-000000000001", party.getStockSourceUuid());
		assertEquals(Collections.emptyList(), party.getTags());
		assertNull(party.getLocationUuid());
	}
}

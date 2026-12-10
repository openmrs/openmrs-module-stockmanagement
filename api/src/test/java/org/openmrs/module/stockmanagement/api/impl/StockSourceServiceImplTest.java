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
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;
import org.openmrs.api.ValidationException;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.PartyService;
import org.openmrs.module.stockmanagement.api.StockSourceService;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.PartySearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class StockSourceServiceImplTest extends BaseModuleContextSensitiveTest {
	
	@Autowired
	private StockSourceService stockSourceService;
	
	@Autowired
	private PartyService partyService;
	
	@Test
	public void saveStockSource_shouldGiveANewStockSourceAParty() {
		StockSource stockSource = stockSourceService.saveStockSource(newStockSource());
		
		assertNotNull(partyService.getPartyByStockSource(stockSource));
	}
	
	@Test
	public void saveStockSource_shouldKeepThePartyWhenTheStockSourceIsSavedAgain() {
		StockSource stockSource = stockSourceService.saveStockSource(newStockSource());
		Party party = partyService.getPartyByStockSource(stockSource);
		
		stockSource.setName("Renamed Stores");
		stockSourceService.saveStockSource(stockSource);
		Context.flushSession();
		
		assertEquals(party, partyService.getPartyByStockSource(stockSource));
		assertEquals(1, partyService.getParties(PartySearch.builder().hasStockSource(true).build()).stream()
		        .filter(p -> stockSource.equals(p.getStockSource())).count());
	}
	
	@Test
	public void voidStockSource_shouldRejectAReasonThatIsTooLong() {
		StockSource stockSource = stockSourceService.saveStockSource(newStockSource());
		
		assertThrows(ValidationException.class,
		    () -> stockSourceService.voidStockSource(stockSource, StringUtils.repeat("a", 256)));
	}
	
	private StockSource newStockSource() {
		StockSource stockSource = new StockSource();
		stockSource.setName("Medical Stores");
		stockSource.setAcronym("NMS");
		stockSource.setSourceType(Context.getConceptService().getConcept(3));
		return stockSource;
	}
}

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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;
import org.openmrs.api.ValidationException;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.StockManagementService;
import org.openmrs.module.stockmanagement.api.StockSourceService;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class StockSourceServiceImplTest extends BaseModuleContextSensitiveTest {
	
	@Autowired
	private StockSourceService stockSourceService;
	
	@Autowired
	private StockManagementService stockManagementService;
	
	@Autowired
	private StockSourceDAO dao;
	
	@Test
	public void saveStockSource_shouldGiveANewStockSourceAParty() {
		StockSource stockSource = stockSourceService.saveStockSource(newStockSource());
		
		assertNotNull(stockManagementService.getPartyByStockSource(stockSource));
	}
	
	@Test
	public void saveStockSource_shouldKeepThePartyWhenTheStockSourceIsSavedAgain() {
		StockSource stockSource = stockSourceService.saveStockSource(newStockSource());
		Party party = stockManagementService.getPartyByStockSource(stockSource);
		
		stockSource.setName("Renamed Stores");
		stockSourceService.saveStockSource(stockSource);
		Context.flushSession();
		
		assertEquals(party, stockManagementService.getPartyByStockSource(stockSource));
		assertEquals(1, stockManagementService.findParty(null, true).stream()
		        .filter(p -> stockSource.equals(p.getStockSource())).count());
	}
	
	@Test
	public void voidStockSource_shouldRejectAReasonThatIsTooLong() {
		StockSource stockSource = stockSourceService.saveStockSource(newStockSource());
		
		assertThrows(ValidationException.class,
		    () -> stockSourceService.voidStockSource(stockSource, StringUtils.repeat("a", 256)));
	}
	
	@Test
	public void saveStockSource_shouldRejectANameThatIsTakenAndSayWhichOne() {
		stockSourceService.saveStockSource(newStockSource());
		
		ValidationException exception = assertThrows(ValidationException.class,
		    () -> stockSourceService.saveStockSource(newStockSource(" medical stores ", "MS")));
		
		assertEquals(1, exception.getErrors().getErrorCount());
		assertEquals("stockmanagement.stocksource.name.duplicate", exception.getErrors().getFieldError("name").getCode());
		assertTrue(exception.getMessage().contains("A stock source named \"Medical Stores\" already exists"));
	}
	
	@Test
	public void saveStockSource_shouldRejectAnAcronymThatIsTakenAndSayByWhichStockSource() {
		stockSourceService.saveStockSource(newStockSource());
		
		ValidationException exception = assertThrows(ValidationException.class,
		    () -> stockSourceService.saveStockSource(newStockSource("National Stores", "nms")));
		
		assertEquals(1, exception.getErrors().getErrorCount());
		assertEquals("stockmanagement.stocksource.acronym.duplicate",
		    exception.getErrors().getFieldError("acronym").getCode());
		assertTrue(
		    exception.getMessage().contains("The acronym \"NMS\" is already used by the stock source \"Medical Stores\""));
	}
	
	@Test
	public void saveStockSource_shouldIgnoreSpacesAroundTheNameAndAcronymAlreadySaved() {
		stockSourceService.saveStockSource(newStockSource(" Medical Stores ", " NMS "));
		
		ValidationException exception = assertThrows(ValidationException.class,
		    () -> stockSourceService.saveStockSource(newStockSource()));
		
		assertNotNull(exception.getErrors().getFieldError("name"));
		assertNotNull(exception.getErrors().getFieldError("acronym"));
	}
	
	@Test
	public void saveStockSource_shouldAcceptANameThatOnlyStartsLikeAnother() {
		stockSourceService.saveStockSource(newStockSource());
		
		assertNotNull(stockSourceService.saveStockSource(newStockSource("Medical", "NM")).getId());
	}
	
	@Test
	public void saveStockSource_shouldRejectRenamingToANameThatIsTaken() {
		stockSourceService.saveStockSource(newStockSource());
		StockSource other = stockSourceService.saveStockSource(newStockSource("Central Depot", "CD"));
		
		other.setName("Medical Stores");
		
		assertThrows(ValidationException.class, () -> stockSourceService.saveStockSource(other));
	}
	
	@Test
	public void saveStockSource_shouldAcceptTheNameAndAcronymOfAVoidedStockSource() {
		StockSource voided = stockSourceService.saveStockSource(newStockSource());
		stockSourceService.voidStockSource(voided, "closed");
		Context.flushSession();
		
		assertNotNull(stockSourceService.saveStockSource(newStockSource()).getId());
	}
	
	@Test
	public void voidStockSource_shouldVoidAStockSourceThatSharesItsName() {
		stockSourceService.saveStockSource(newStockSource());
		// Saved through the DAO, as duplicates from before this check would be.
		StockSource duplicate = dao.saveStockSource(newStockSource());
		
		assertTrue(stockSourceService.voidStockSource(duplicate, "duplicate").getVoided());
	}
	
	private StockSource newStockSource() {
		return newStockSource("Medical Stores", "NMS");
	}
	
	private StockSource newStockSource(String name, String acronym) {
		StockSource stockSource = new StockSource();
		stockSource.setName(name);
		stockSource.setAcronym(acronym);
		stockSource.setSourceType(Context.getConceptService().getConcept(3));
		return stockSource;
	}
}

/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.jobs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.StockItemService;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.dto.ImportResult;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockItemSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class StockItemImportJobTest extends BaseModuleContextSensitiveTest {
	
	private static final String TEST_DATA = "org/openmrs/module/stockmanagement/api/StockManagementTestData.xml";
	
	private static final String IMPORT_FILE = "org/openmrs/module/stockmanagement/api/StockItemsImport2.csv";
	
	@Autowired
	private StockItemService service;
	
	@Autowired
	private StockSourceDAO stockSourceDAO;
	
	@BeforeEach
	public void setup() {
		executeDataSet(TEST_DATA);
	}
	
	@Test
	public void importStockItems_shouldCreateStockItemsFromTheFile() throws Exception {
		Path path = Paths.get(getClass().getClassLoader().getResource(IMPORT_FILE).toURI());
		
		ImportResult importResult = service.importStockItems(path, false);
		
		assertTrue(importResult.getSuccess(), String.join(", ", importResult.getErrors()));
		List<StockItem> stockItems = service.getStockItems(StockItemSearch.builder().includeVoided(true).build());
		assertEquals(5, stockItems.size());
		
		StockItem drugItem = stockItems.stream().filter(p -> p.getDrug() != null && p.getDrug().getDrugId().equals(2))
		        .findFirst().get();
		assertTrue(drugItem.getHasExpiration());
		assertEquals("TEST 2", drugItem.getCommonName());
		assertNull(drugItem.getAcronym());
		assertEquals("National Medical Stores", drugItem.getPreferredVendor().getName());
		assertEquals(20, drugItem.getDispensingUnit().getConceptId());
		assertEquals(20, drugItem.getDispensingUnitPackagingUoM().getPackagingUom().getConceptId());
		assertEquals(0, drugItem.getReorderLevel().compareTo(BigDecimal.valueOf(50)));
		assertEquals(20, drugItem.getReorderLevelUOM().getPackagingUom().getConceptId());
		assertEquals(0, drugItem.getPurchasePrice().compareTo(BigDecimal.valueOf(13)));
		assertEquals(20, drugItem.getPurchasePriceUoM().getPackagingUom().getConceptId());
		
		StockItem conceptItem = stockItems.stream().filter(p -> p.getConcept().getConceptId().equals(5497)).findFirst()
		        .get();
		assertFalse(conceptItem.getHasExpiration());
		assertEquals("TEST 2", conceptItem.getCommonName());
		assertNull(conceptItem.getAcronym());
		assertEquals("Uganda Medical Stores", conceptItem.getPreferredVendor().getName());
		assertEquals(20, conceptItem.getDispensingUnit().getConceptId());
		assertEquals(20, conceptItem.getDispensingUnitPackagingUoM().getPackagingUom().getConceptId());
		assertEquals(0, conceptItem.getReorderLevel().compareTo(BigDecimal.valueOf(50)));
		assertEquals(20, conceptItem.getReorderLevelUOM().getPackagingUom().getConceptId());
		assertEquals(0, conceptItem.getPurchasePrice().compareTo(BigDecimal.valueOf(13)));
		assertEquals(20, conceptItem.getPurchasePriceUoM().getPackagingUom().getConceptId());
	}
	
	@Test
	public void importStockItems_shouldUpdateStockItemsThatAlreadyExist() throws Exception {
		Path path = Files.createTempFile("stock-items", ".csv");
		Files.write(path, Collections.singletonList("2,456,yes,7,6,20,20,1,TEST 2,,,50,20,13,20,"));
		service.importStockItems(path, false);
		Context.flushSession();
		Files.write(path, Collections.singletonList("2,456,yes,7,6,20,20,1,RENAMED,,,60,20,13,20,"));
		
		ImportResult importResult = service.importStockItems(path, false);
		Context.flushSession();
		Context.clearSession();
		
		assertTrue(importResult.getSuccess(), String.join(", ", importResult.getErrors()));
		List<StockItem> stockItems = service.getStockItems(StockItemSearch.builder().includeVoided(true).build());
		assertEquals(1, stockItems.size());
		assertEquals("RENAMED", stockItems.get(0).getCommonName());
		assertEquals(0, stockItems.get(0).getReorderLevel().compareTo(BigDecimal.valueOf(60)));
	}
	
	@Test
	public void importStockItems_shouldPreferAVendorWhoseNameMatchesExactly() throws Exception {
		StockSource acmeSupplies = new StockSource();
		acmeSupplies.setName("Acme Supplies");
		acmeSupplies.setAcronym("ACS");
		acmeSupplies.setSourceType(Context.getConceptService().getConcept(3));
		stockSourceDAO.saveStockSource(acmeSupplies);
		StockSource acme = new StockSource();
		acme.setName("Acme");
		acme.setAcronym("ACM");
		acme.setSourceType(Context.getConceptService().getConcept(3));
		stockSourceDAO.saveStockSource(acme);
		Path path = Files.createTempFile("stock-items", ".csv");
		Files.write(path, Collections.singletonList("2,456,yes,7,6,20,20,1,TEST 2,,Acme,50,20,13,20,ACM-001"));
		
		ImportResult importResult = service.importStockItems(path, false);
		
		assertTrue(importResult.getSuccess(), String.join(", ", importResult.getErrors()));
		StockItem stockItem = service.getStockItems(StockItemSearch.builder().includeVoided(true).build()).stream()
		        .filter(p -> p.getDrug() != null && p.getDrug().getDrugId().equals(2)).findFirst().get();
		assertEquals("Acme", stockItem.getPreferredVendor().getName());
	}
}

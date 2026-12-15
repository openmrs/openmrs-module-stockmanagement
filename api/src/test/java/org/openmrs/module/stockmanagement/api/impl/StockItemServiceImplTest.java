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

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.openmrs.Drug;
import org.openmrs.module.stockmanagement.api.search.StockBatchSearch;
import org.openmrs.module.stockmanagement.api.model.StockItemTransaction;
import org.openmrs.module.stockmanagement.api.model.StockBatch;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.dao.StockManagementDao;
import org.openmrs.Location;
import org.openmrs.api.APIException;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.StockItemService;
import org.openmrs.module.stockmanagement.api.db.StockItemDAO;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.dto.ImportResult;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUomReference;
import org.openmrs.module.stockmanagement.api.model.StockItemReference;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockItemSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class StockItemServiceImplTest extends BaseModuleContextSensitiveTest {
	
	private static final String TEST_DATA = "org/openmrs/module/stockmanagement/api/StockManagementTestData.xml";
	
	private static final String IMPORT_FILE = "org/openmrs/module/stockmanagement/api/StockItemsImport2.csv";
	
	@Autowired
	private StockItemService service;
	
	@Autowired
	private StockItemDAO dao;
	
	@Autowired
	private StockSourceDAO stockSourceDAO;
	
	@Autowired
	private StockManagementDao stockManagementDao;
	
	private int stockSourceCount;
	
	@Test
	public void saveStockItem_shouldSaveANewStockItemTogetherWithItsDispensingPackagingUnit() {
		Drug drug = Context.getConceptService().getDrug(3);
		StockItem stockItem = new StockItem();
		stockItem.setDrug(drug);
		stockItem.setConcept(drug.getConcept());
		stockItem.setIsDrug(true);
		stockItem.setHasExpiration(false);
		StockItemPackagingUOM packagingUom = newPackagingUom(stockItem);
		stockItem.setDispensingUnitPackagingUoM(packagingUom);
		
		service.saveStockItem(stockItem, packagingUom);
		Context.flushSession();
		Context.clearSession();
		
		StockItem saved = service.getStockItemByUuid(stockItem.getUuid());
		assertEquals(packagingUom.getUuid(), saved.getDispensingUnitPackagingUoM().getUuid());
		assertEquals(saved, saved.getDispensingUnitPackagingUoM().getStockItem());
	}
	
	@Test
	public void getStockItems_shouldFindStockItemsByTheNameOfTheirDrug() {
		StockItem stockItem = saveStockItem();
		saveStockItem(Context.getConceptService().getDrug(11));
		Context.flushSession();
		updateSearchIndex();
		StockItemSearch search = StockItemSearch.builder().query(stockItem.getDrug().getName()).build();
		
		assertEquals(Collections.singletonList(stockItem), service.getStockItems(search));
		assertEquals(1, service.countStockItems(search));
	}
	
	@Test
	public void getStockItems_shouldFindStockItemsByTheirCommonName() {
		StockItem stockItem = saveStockItem();
		stockItem.setCommonName("Dawa ya kikohozi");
		saveStockItem(Context.getConceptService().getDrug(11)).setCommonName("Dawa ya homa");
		Context.flushSession();
		updateSearchIndex();
		
		assertEquals(Collections.singletonList(stockItem),
		    service.getStockItems(StockItemSearch.builder().query("kikohozi").build()));
	}
	
	@Test
	public void getStockItems_shouldRejectTextTogetherWithStockItemIdsDrugsOrConcepts() {
		StockItemSearch search = StockItemSearch.builder().query("aspirin").stockItemIds(Collections.singletonList(1))
		        .build();
		
		assertThrows(IllegalArgumentException.class, () -> service.getStockItems(search));
	}
	
	@Test
	public void getStockItems_shouldFindNothingWhenTheTextMatchesNothing() {
		saveStockItem();
		Context.flushSession();
		updateSearchIndex();
		StockItemSearch search = StockItemSearch.builder().query("zzqqxx").build();
		
		assertEquals(Collections.emptyList(), service.getStockItems(search));
		assertEquals(0, service.countStockItems(search));
	}
	
	@Test
	public void getStockBatches_shouldReturnOnlyTheBatchesWithStockTransactionsAtTheLocation() {
		StockItem stockItem = saveStockItem();
		StockItemPackagingUOM packagingUom = dao.saveStockItemPackagingUOM(newPackagingUom(stockItem));
		Location location = Context.getLocationService().getLocation(1);
		Party party = new Party();
		party.setLocation(location);
		stockManagementDao.saveParty(party);
		StockBatch inStock = saveStockBatch(stockItem, "BN-1");
		StockBatch usedUp = saveStockBatch(stockItem, "BN-2");
		saveStockBatch(stockItem, "BN-3");
		saveStockTransaction(party, inStock, packagingUom, 10);
		saveStockTransaction(party, usedUp, packagingUom, 10);
		saveStockTransaction(party, usedUp, packagingUom, -10);
		Context.flushSession();
		
		assertEquals(Arrays.asList(inStock, usedUp),
		    service.getStockBatches(StockBatchSearch.builder().location(location).build()));
		assertEquals(Collections.singletonList(inStock),
		    service.getStockBatches(StockBatchSearch.builder().location(location).excludeEmptyStock(true).build()));
	}
	
	@Test
	public void getStockBatches_shouldReturnNothingForALocationThatHoldsNoStock() {
		saveStockBatch(saveStockItem(), "BN-1");
		Context.flushSession();
		Location location = Context.getLocationService().getLocation(2);
		
		assertEquals(Collections.emptyList(),
		    service.getStockBatches(StockBatchSearch.builder().location(location).build()));
	}
	
	@Test
	public void importStockItems_shouldCreateStockItemsFromTheFile() throws Exception {
		executeDataSet(TEST_DATA);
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
		executeDataSet(TEST_DATA);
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
		executeDataSet(TEST_DATA);
		saveStockSource("Acme Supplies", "ACS");
		saveStockSource("Acme", "ACM");
		Path path = Files.createTempFile("stock-items", ".csv");
		Files.write(path, Collections.singletonList("2,456,yes,7,6,20,20,1,TEST 2,,Acme,50,20,13,20,ACM-001"));
		
		ImportResult importResult = service.importStockItems(path, false);
		
		assertTrue(importResult.getSuccess(), String.join(", ", importResult.getErrors()));
		StockItem stockItem = service.getStockItems(StockItemSearch.builder().includeVoided(true).build()).stream()
		        .filter(p -> p.getDrug() != null && p.getDrug().getDrugId().equals(2)).findFirst().get();
		assertEquals("Acme", stockItem.getPreferredVendor().getName());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldSaveReferenceWithAllProperties() {
		StockItemPackagingUomReference savedReference = saveReference();
		assertNotNull(savedReference);
		assertNotNull(savedReference.getUuid());
		
		Context.flushSession();
		Context.clearSession();
		
		StockItemPackagingUomReference fetched = service.getStockItemPackagingUomReferenceByUuid(savedReference.getUuid());
		assertNotNull(fetched);
		assertEquals("M221680001EP30T", fetched.getStockReferenceCode());
		assertEquals("UNHTS packaging reference", fetched.getName());
		assertEquals("UNHTS packaging reference description", fetched.getDescription());
		assertNotNull(fetched.getStockItemPackagingUOM());
		assertEquals(0, fetched.getStockItemPackagingUOM().getFactor().compareTo(BigDecimal.valueOf(30)));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectNonExistentPackagingUom() {
		StockSource stockSource = saveStockSource();
		
		StockItemPackagingUOM nonExistentPackagingUom = new StockItemPackagingUOM();
		nonExistentPackagingUom.setUuid("non-existent-packaging-uom-uuid");
		
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(nonExistentPackagingUom);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode("M221680001EP30T");
		
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(reference));
		assertThat(e.getMessage(), containsString("packaging UOM"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectMissingStockSource() {
		StockItem stockItem = saveStockItem();
		
		StockItemPackagingUOM packagingUom = newPackagingUom(stockItem);
		dao.saveStockItemPackagingUOM(packagingUom);
		
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setStockReferenceCode("M221680001EP30T");
		
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(reference));
		assertThat(e.getMessage(), containsString("Stock source"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectBlankReferenceCode() {
		StockItem stockItem = saveStockItem();
		
		StockItemPackagingUOM packagingUom = newPackagingUom(stockItem);
		dao.saveStockItemPackagingUOM(packagingUom);
		
		StockSource stockSource = saveStockSource();
		
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode("   ");
		
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(reference));
		assertThat(e.getMessage(), containsString("Stock reference code is required"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectDuplicateActiveSourceAndCode() {
		StockItemPackagingUomReference savedReference = saveReference();
		
		StockItemPackagingUomReference duplicate = new StockItemPackagingUomReference();
		duplicate.setStockItemPackagingUOM(savedReference.getStockItemPackagingUOM());
		duplicate.setReferenceSource(savedReference.getReferenceSource());
		duplicate.setStockReferenceCode("M221680001EP30T");
		
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(duplicate));
		// the search stops finding dormant references, so the message names the reference
		// that holds the code
		assertThat(e.getMessage(), containsString("already exists"));
		assertThat(e.getMessage(), containsString(savedReference.getUuid()));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldAllowSameCodeFromDifferentSource() {
		StockItemPackagingUomReference savedReference = saveReference();
		
		StockSource otherSource = saveStockSource();
		StockItemPackagingUomReference otherNamespaceReference = new StockItemPackagingUomReference();
		otherNamespaceReference.setStockItemPackagingUOM(savedReference.getStockItemPackagingUOM());
		otherNamespaceReference.setReferenceSource(otherSource);
		otherNamespaceReference.setStockReferenceCode("M221680001EP30T");
		
		StockItemPackagingUomReference saved = service.saveStockItemPackagingUomReference(otherNamespaceReference);
		assertNotNull(saved);
		assertNotNull(saved.getUuid());
	}
	
	@Test
	public void getStockItemPackagingUomReferencesBySourceAndCode_shouldReturnTheReferenceOfTheSourceWithThatCode() {
		StockItemPackagingUomReference savedReference = saveReference();
		String stockSourceUuid = savedReference.getReferenceSource().getUuid();
		
		assertEquals(Collections.singletonList(savedReference),
		    service.getStockItemPackagingUomReferencesBySourceAndCode(stockSourceUuid, "M221680001EP30T"));
		assertEquals(Collections.emptyList(),
		    service.getStockItemPackagingUomReferencesBySourceAndCode(stockSourceUuid, "UNKNOWN-CODE"));
	}
	
	@Test
	public void getStockItemPackagingUomReferencesBySourceAndCode_shouldReturnEmptyListForUnknownSource() {
		List<StockItemPackagingUomReference> references = service
		        .getStockItemPackagingUomReferencesBySourceAndCode("unknown-source-uuid", "M221680001EP30T");
		assertNotNull(references);
		assertTrue(references.isEmpty());
	}
	
	@Test
	public void getStockItemPackagingUomReferencesByPackagingUom_shouldReturnReferencesOfThePackagingUom() {
		StockItemPackagingUomReference savedReference = saveReference();
		
		List<StockItemPackagingUomReference> references = service.getStockItemPackagingUomReferencesByPackagingUom(
		    savedReference.getStockItemPackagingUOM().getUuid(), false);
		assertNotNull(references);
		assertEquals(1, references.size());
		assertEquals(savedReference.getUuid(), references.get(0).getUuid());
	}
	
	@Test
	public void voidStockItemPackagingUomReference_shouldVoidTheReference() {
		StockItemPackagingUomReference savedReference = saveReference();
		
		service.voidStockItemPackagingUomReference(savedReference.getUuid(), "test void");
		Context.flushSession();
		Context.clearSession();
		
		StockItemPackagingUomReference voidedReference = service
		        .getStockItemPackagingUomReferenceByUuid(savedReference.getUuid());
		assertNotNull(voidedReference);
		assertTrue(voidedReference.getVoided());
		assertEquals("test void", voidedReference.getVoidReason());
	}
	
	@Test
	public void voidStockItemPackagingUomReference_shouldBeANoOpWhenAlreadyVoided() {
		StockItemPackagingUomReference savedReference = saveReference();
		
		service.voidStockItemPackagingUomReference(savedReference.getUuid(), "test void");
		Context.flushSession();
		Context.clearSession();
		
		// a second void must not append the suffix again or replace the original void reason
		service.voidStockItemPackagingUomReference(savedReference.getUuid(), "second void");
		Context.flushSession();
		Context.clearSession();
		
		StockItemPackagingUomReference voidedReference = service
		        .getStockItemPackagingUomReferenceByUuid(savedReference.getUuid());
		assertTrue(voidedReference.getVoided());
		assertTrue(voidedReference.getStockReferenceCode().endsWith("(voided " + savedReference.getId() + ")")
		        && !voidedReference.getStockReferenceCode()
		                .endsWith("(voided " + savedReference.getId() + ") (voided " + savedReference.getId() + ")"));
		assertEquals("test void", voidedReference.getVoidReason());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldReuseACodeVoidedInTheSameTransaction() {
		StockItemPackagingUomReference reference = saveReference();
		service.voidStockItemPackagingUomReference(reference.getUuid(), "moved");
		
		StockItemPackagingUomReference replacement = new StockItemPackagingUomReference();
		replacement.setStockItemPackagingUOM(reference.getStockItemPackagingUOM());
		replacement.setReferenceSource(reference.getReferenceSource());
		replacement.setStockReferenceCode("M221680001EP30T");
		assertNotNull(service.saveStockItemPackagingUomReference(replacement).getId());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldAllowRecreatingAfterVoid() {
		StockItemPackagingUomReference savedReference = saveReference();
		
		service.voidStockItemPackagingUomReference(savedReference.getUuid(), "test void");
		Context.flushSession();
		Context.clearSession();
		
		// voiding releases the source/code pair, so a replacement reference can reuse it
		StockItemPackagingUomReference replacement = new StockItemPackagingUomReference();
		replacement.setStockItemPackagingUOM(savedReference.getStockItemPackagingUOM());
		replacement.setReferenceSource(savedReference.getReferenceSource());
		replacement.setStockReferenceCode("M221680001EP30T");
		StockItemPackagingUomReference recreated = service.saveStockItemPackagingUomReference(replacement);
		assertNotNull(recreated);
		assertNotNull(recreated.getUuid());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectDuplicateCodeWhenEditingAnExistingReference() {
		StockItemPackagingUomReference firstReference = saveReference();
		
		StockItemPackagingUomReference secondReference = new StockItemPackagingUomReference();
		secondReference.setStockItemPackagingUOM(firstReference.getStockItemPackagingUOM());
		secondReference.setReferenceSource(firstReference.getReferenceSource());
		secondReference.setStockReferenceCode("OTHER-CODE");
		service.saveStockItemPackagingUomReference(secondReference);
		
		// the duplicate check must run without flushing the pending code edit, or the database
		// unique constraint rejects it before the service's "already exists" message is raised
		secondReference.setStockReferenceCode("M221680001EP30T");
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(secondReference));
		assertThat(e.getMessage(), containsString("already exists"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldUpdateAnExistingReference() {
		StockItemPackagingUomReference reference = saveReference();
		reference.setName("renamed");
		service.saveStockItemPackagingUomReference(reference);
		Context.flushSession();
		Context.clearSession();
		
		assertEquals("renamed", service.getStockItemPackagingUomReferenceByUuid(reference.getUuid()).getName());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectEditingAVoidedReference() {
		StockItemPackagingUomReference reference = saveReference();
		
		service.voidStockItemPackagingUomReference(reference.getUuid(), "test void");
		Context.flushSession();
		Context.clearSession();
		
		StockItemPackagingUomReference voidedReference = service
		        .getStockItemPackagingUomReferenceByUuid(reference.getUuid());
		voidedReference.setStockReferenceCode("M221680001EP30T");
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(voidedReference));
		assertThat(e.getMessage(), containsString("voided"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectAReferenceCodeTooLongToVoid() {
		StockItem stockItem = saveStockItem();
		StockItemPackagingUOM packagingUom = newPackagingUom(stockItem);
		dao.saveStockItemPackagingUOM(packagingUom);
		StockSource stockSource = saveStockSource();
		
		// 235 characters is the longest code voiding can still suffix within VARCHAR(255)
		char[] longestVoidableCode = new char[235];
		Arrays.fill(longestVoidableCode, 'X');
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode(new String(longestVoidableCode));
		assertNotNull(service.saveStockItemPackagingUomReference(reference).getId());
		
		// one character more and the (voided <id>) suffix would not fit
		char[] tooLongCode = new char[236];
		Arrays.fill(tooLongCode, 'X');
		StockItemPackagingUomReference tooLong = new StockItemPackagingUomReference();
		tooLong.setStockItemPackagingUOM(packagingUom);
		tooLong.setReferenceSource(stockSource);
		tooLong.setStockReferenceCode(new String(tooLongCode));
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(tooLong));
		assertThat(e.getMessage(), containsString("too long"));
	}
	
	@Test
	public void voidStockItemPackagingUomReference_shouldRejectALegacyCodeTooLongForTheSuffix() {
		StockItem stockItem = saveStockItem();
		StockItemPackagingUOM packagingUom = newPackagingUom(stockItem);
		dao.saveStockItemPackagingUOM(packagingUom);
		StockSource stockSource = saveStockSource();
		
		// a row saved before the save-side length guard existed: inserted through the dao, since
		// the service would no longer accept a code the (voided <id>) suffix cannot fit
		StockItemPackagingUomReference legacy = new StockItemPackagingUomReference();
		legacy.setStockItemPackagingUOM(packagingUom);
		legacy.setReferenceSource(stockSource);
		char[] legacyCode = new char[250];
		Arrays.fill(legacyCode, 'X');
		legacy.setStockReferenceCode(new String(legacyCode));
		StockItemPackagingUomReference saved = dao.saveStockItemPackagingUomReference(legacy);
		
		APIException e = assertThrows(APIException.class,
		    () -> service.voidStockItemPackagingUomReference(saved.getUuid(), "test void"));
		assertThat(e.getMessage(), containsString("too long"));
		
		// the failed void must not have left the managed entity half-voided (voided set, code
		// unsuffixed): re-reading after a flush shows the reference as it was
		Context.flushSession();
		Context.clearSession();
		StockItemPackagingUomReference untouched = service.getStockItemPackagingUomReferenceByUuid(saved.getUuid());
		assertFalse(untouched.getVoided());
		assertEquals(new String(legacyCode), untouched.getStockReferenceCode());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectAPackagingUomVoidedInTheDatabase() {
		StockItem stockItem = saveStockItem();
		StockItemPackagingUOM packagingUom = newPackagingUom(stockItem);
		dao.saveStockItemPackagingUOM(packagingUom);
		voidPackagingUom(packagingUom.getUuid());
		Context.flushSession();
		Context.clearSession();
		
		// a stale detached copy still claims non-voided: the guard must test the fetched row
		StockItemPackagingUOM staleCopy = new StockItemPackagingUOM();
		staleCopy.setId(packagingUom.getId());
		staleCopy.setUuid(packagingUom.getUuid());
		staleCopy.setVoided(false);
		
		StockSource stockSource = saveStockSource();
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(staleCopy);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode("M221680001EP30T");
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(reference));
		assertThat(e.getMessage(), containsString("voided stock item packaging UOM"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectAStockSourceThatDoesNotExist() {
		StockItem stockItem = saveStockItem();
		StockItemPackagingUOM packagingUom = newPackagingUom(stockItem);
		dao.saveStockItemPackagingUOM(packagingUom);
		
		// a fabricated source with a valid-looking id: the uuid existence check must catch it
		// before it dies at flush on the foreign key
		StockSource fabricated = new StockSource();
		fabricated.setId(999999);
		fabricated.setUuid("non-existent-source-uuid");
		
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setReferenceSource(fabricated);
		reference.setStockReferenceCode("M221680001EP30T");
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(reference));
		assertThat(e.getMessage(), containsString("Stock source is required and must exist"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectAVoidedStockSource() {
		StockItem stockItem = saveStockItem();
		StockItemPackagingUOM packagingUom = newPackagingUom(stockItem);
		dao.saveStockItemPackagingUOM(packagingUom);
		
		StockSource stockSource = saveStockSource();
		stockSource.setVoided(true);
		stockSourceDAO.saveStockSource(stockSource);
		Context.flushSession();
		Context.clearSession();
		
		// the caller's copy still shows the source as active: the guard must test the fetched row
		stockSource.setVoided(false);
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode("M221680001EP30T");
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(reference));
		assertThat(e.getMessage(), containsString("voided stock source"));
	}
	
	@Test
	public void getStockItemPackagingUomReferencesBySourceAndCode_shouldExcludeReferencesOfAVoidedSource() {
		StockItemPackagingUomReference savedReference = saveReference();
		StockSource stockSource = savedReference.getReferenceSource();
		stockSource.setVoided(true);
		stockSourceDAO.saveStockSource(stockSource);
		Context.flushSession();
		Context.clearSession();
		
		// the reference row stays active, but its code must not resolve for a voided source
		assertEquals(Collections.emptyList(),
		    service.getStockItemPackagingUomReferencesBySourceAndCode(stockSource.getUuid(), "M221680001EP30T"));
	}
	
	@Test
	public void getStockItemPackagingUomReferencesBySourceAndCode_shouldExcludeReferencesOfAVoidedPackagingUom() {
		StockItemPackagingUomReference savedReference = saveReference();
		voidPackagingUom(savedReference.getStockItemPackagingUOM().getUuid());
		Context.flushSession();
		Context.clearSession();
		
		// the REST search uses the same resolvable filter as the resolve, so a client is never
		// handed a stockItemPackagingUomUuid that stockitempackaginguom answers 404 for
		List<StockItemPackagingUomReference> references = service.getStockItemPackagingUomReferencesBySourceAndCode(
		    savedReference.getReferenceSource().getUuid(), "M221680001EP30T");
		assertNotNull(references);
		assertTrue(references.isEmpty());
	}
	
	private StockItem saveStockItem() {
		return saveStockItem(Context.getConceptService().getDrug(3));
	}
	
	private StockItem saveStockItem(Drug drug) {
		StockItem stockItem = new StockItem();
		stockItem.setDrug(drug);
		stockItem.setConcept(drug.getConcept());
		stockItem.setIsDrug(true);
		stockItem.setHasExpiration(false);
		return dao.saveStockItem(stockItem);
	}
	
	private StockBatch saveStockBatch(StockItem stockItem, String batchNo) {
		StockBatch stockBatch = new StockBatch();
		stockBatch.setStockItem(stockItem);
		stockBatch.setBatchNo(batchNo);
		return dao.saveStockBatch(stockBatch);
	}
	
	private void saveStockTransaction(Party party, StockBatch stockBatch, StockItemPackagingUOM packagingUom, int quantity) {
		StockItemTransaction transaction = new StockItemTransaction();
		transaction.setCreator(Context.getAuthenticatedUser());
		transaction.setDateCreated(new Date());
		transaction.setParty(party);
		transaction.setStockItem(stockBatch.getStockItem());
		transaction.setStockBatch(stockBatch);
		transaction.setStockItemPackagingUOM(packagingUom);
		transaction.setQuantity(BigDecimal.valueOf(quantity));
		stockManagementDao.saveStockItemTransaction(transaction);
	}
	
	private StockItemPackagingUOM newPackagingUom(StockItem stockItem) {
		StockItemPackagingUOM packagingUom = new StockItemPackagingUOM();
		packagingUom.setStockItem(stockItem);
		packagingUom.setPackagingUom(stockItem.getConcept());
		packagingUom.setFactor(BigDecimal.ONE);
		return packagingUom;
	}
	
	private void voidPackagingUom(String uuid) {
		StockItemPackagingUOM packagingUom = dao.getStockItemPackagingUOMByUuid(uuid);
		packagingUom.setVoided(true);
		packagingUom.setVoidedBy(Context.getAuthenticatedUser());
		packagingUom.setDateVoided(new Date());
		packagingUom.setVoidReason("test void");
		dao.saveStockItemPackagingUOM(packagingUom);
	}
	
	private StockSource saveStockSource() {
		stockSourceCount++;
		return saveStockSource("Medical Stores " + stockSourceCount, "MS" + stockSourceCount);
	}
	
	private StockSource saveStockSource(String name, String acronym) {
		StockSource stockSource = new StockSource();
		stockSource.setName(name);
		stockSource.setAcronym(acronym);
		stockSource.setSourceType(Context.getConceptService().getConcept(3));
		return stockSourceDAO.saveStockSource(stockSource);
	}
	
	private StockItemPackagingUomReference saveReference() {
		StockItem stockItem = saveStockItem();
		StockItemPackagingUOM packagingUom = newPackagingUom(stockItem);
		packagingUom.setFactor(BigDecimal.valueOf(30));
		dao.saveStockItemPackagingUOM(packagingUom);
		
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setReferenceSource(saveStockSource());
		reference.setStockReferenceCode("M221680001EP30T");
		reference.setName("UNHTS packaging reference");
		reference.setDescription("UNHTS packaging reference description");
		return service.saveStockItemPackagingUomReference(reference);
	}
}

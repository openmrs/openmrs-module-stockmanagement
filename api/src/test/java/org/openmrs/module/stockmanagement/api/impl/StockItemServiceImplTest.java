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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;

import org.apache.commons.lang3.ArrayUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Drug;
import org.openmrs.Location;
import org.openmrs.api.APIException;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.StockItemService;
import org.openmrs.module.stockmanagement.api.db.StockItemDAO;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.model.StockBatch;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUomReference;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockBatchSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class StockItemServiceImplTest extends BaseModuleContextSensitiveTest {
	
	private static final String TEST_DATA = "org/openmrs/module/stockmanagement/api/StockItemTestData.xml";
	
	private static final String CODE = "M221680001EP30T";
	
	private static final String VOIDED_STOCK_SOURCE_UUID = "50000000-0000-0000-0000-000000000004";
	
	private static final String VOIDED_PACKAGING_UOM_UUID = "20000000-0000-0000-0000-000000000003";
	
	@Autowired
	private StockItemService service;
	
	@Autowired
	private StockItemDAO dao;
	
	@Autowired
	private StockSourceDAO stockSourceDAO;
	
	private StockItem stockItem;
	
	private StockItemPackagingUOM packagingUom;
	
	private StockSource stockSource;
	
	private StockSource otherSource;
	
	private StockItemPackagingUomReference reference;
	
	@BeforeEach
	public void setup() {
		executeDataSet(TEST_DATA);
		stockItem = dao.getStockItemByUuid("10000000-0000-0000-0000-000000000001");
		packagingUom = dao.getStockItemPackagingUOMByUuid("20000000-0000-0000-0000-000000000001");
		stockSource = stockSourceDAO.getStockSourceByUuid("50000000-0000-0000-0000-000000000001");
		otherSource = stockSourceDAO.getStockSourceByUuid("50000000-0000-0000-0000-000000000003");
		reference = dao.getStockItemPackagingUomReferenceByUuid("40000000-0000-0000-0000-000000000001");
	}
	
	// rows loaded from the dataset are not indexed, so updateSearchIndex has to cover stock items too
	@Override
	public Class<?>[] getIndexedTypes() {
		return ArrayUtils.add(super.getIndexedTypes(), StockItem.class);
	}
	
	@Test
	public void saveStockItem_shouldSaveANewStockItemTogetherWithItsDispensingPackagingUnit() {
		Drug drug = Context.getConceptService().getDrug(2);
		StockItem newStockItem = new StockItem();
		newStockItem.setDrug(drug);
		newStockItem.setConcept(drug.getConcept());
		newStockItem.setIsDrug(true);
		newStockItem.setHasExpiration(false);
		StockItemPackagingUOM newPackagingUom = new StockItemPackagingUOM();
		newPackagingUom.setStockItem(newStockItem);
		newPackagingUom.setPackagingUom(drug.getConcept());
		newPackagingUom.setFactor(BigDecimal.ONE);
		newStockItem.setDispensingUnitPackagingUoM(newPackagingUom);
		
		service.saveStockItem(newStockItem, newPackagingUom);
		Context.flushSession();
		Context.clearSession();
		
		StockItem saved = service.getStockItemByUuid(newStockItem.getUuid());
		assertEquals(newPackagingUom.getUuid(), saved.getDispensingUnitPackagingUoM().getUuid());
		assertEquals(saved, saved.getDispensingUnitPackagingUoM().getStockItem());
	}
	
	@Test
	public void getStockItems_shouldFindStockItemsByTheNameOfTheirDrug() {
		updateSearchIndex();
		StockItemSearch search = StockItemSearch.builder().query("NYQUIL").build();
		
		assertEquals(Collections.singletonList(stockItem), service.getStockItems(search));
		assertEquals(1, service.countStockItems(search));
	}
	
	@Test
	public void getStockItems_shouldFindStockItemsByTheirCommonName() {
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
		updateSearchIndex();
		StockItemSearch search = StockItemSearch.builder().query("zzqqxx").build();
		
		assertEquals(Collections.emptyList(), service.getStockItems(search));
		assertEquals(0, service.countStockItems(search));
	}
	
	@Test
	public void getStockBatches_shouldReturnOnlyTheBatchesWithStockTransactionsAtTheLocation() {
		Location location = Context.getLocationService().getLocation(1);
		StockBatch inStock = dao.getStockBatchByUuid("70000000-0000-0000-0000-000000000001");
		StockBatch usedUp = dao.getStockBatchByUuid("70000000-0000-0000-0000-000000000002");
		
		assertEquals(Arrays.asList(inStock, usedUp),
		    service.getStockBatches(StockBatchSearch.builder().location(location).build()));
		assertEquals(Collections.singletonList(inStock),
		    service.getStockBatches(StockBatchSearch.builder().location(location).excludeEmptyStock(true).build()));
	}
	
	@Test
	public void getStockBatches_shouldReturnNothingForALocationThatHoldsNoStock() {
		Location location = Context.getLocationService().getLocation(2);
		
		assertEquals(Collections.emptyList(),
		    service.getStockBatches(StockBatchSearch.builder().location(location).build()));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldSaveReferenceWithAllProperties() {
		StockItemPackagingUomReference newReference = new StockItemPackagingUomReference();
		newReference.setStockItemPackagingUOM(packagingUom);
		newReference.setReferenceSource(otherSource);
		newReference.setStockReferenceCode("DS-001");
		newReference.setName("District packaging reference");
		newReference.setDescription("District packaging reference description");
		
		service.saveStockItemPackagingUomReference(newReference);
		Context.flushSession();
		Context.clearSession();
		
		StockItemPackagingUomReference fetched = service.getStockItemPackagingUomReferenceByUuid(newReference.getUuid());
		assertEquals("DS-001", fetched.getStockReferenceCode());
		assertEquals("District packaging reference", fetched.getName());
		assertEquals("District packaging reference description", fetched.getDescription());
		assertEquals(packagingUom, fetched.getStockItemPackagingUOM());
		assertEquals(otherSource, fetched.getReferenceSource());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectNonExistentPackagingUom() {
		StockItemPackagingUOM nonExistentPackagingUom = new StockItemPackagingUOM();
		nonExistentPackagingUom.setUuid("non-existent-packaging-uom-uuid");
		
		StockItemPackagingUomReference newReference = new StockItemPackagingUomReference();
		newReference.setStockItemPackagingUOM(nonExistentPackagingUom);
		newReference.setReferenceSource(stockSource);
		newReference.setStockReferenceCode(CODE);
		
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(newReference));
		assertThat(e.getMessage(), containsString("packaging UOM"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectMissingStockSource() {
		StockItemPackagingUomReference newReference = new StockItemPackagingUomReference();
		newReference.setStockItemPackagingUOM(packagingUom);
		newReference.setStockReferenceCode(CODE);
		
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(newReference));
		assertThat(e.getMessage(), containsString("Stock source"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectBlankReferenceCode() {
		StockItemPackagingUomReference newReference = new StockItemPackagingUomReference();
		newReference.setStockItemPackagingUOM(packagingUom);
		newReference.setReferenceSource(stockSource);
		newReference.setStockReferenceCode("   ");
		
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(newReference));
		assertThat(e.getMessage(), containsString("Stock reference code is required"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectDuplicateActiveSourceAndCode() {
		StockItemPackagingUomReference duplicate = new StockItemPackagingUomReference();
		duplicate.setStockItemPackagingUOM(packagingUom);
		duplicate.setReferenceSource(stockSource);
		duplicate.setStockReferenceCode(CODE);
		
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(duplicate));
		// the search stops finding dormant references, so the message names the reference
		// that holds the code
		assertThat(e.getMessage(), containsString("already exists"));
		assertThat(e.getMessage(), containsString(reference.getUuid()));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldAllowSameCodeFromDifferentSource() {
		StockItemPackagingUomReference otherNamespaceReference = new StockItemPackagingUomReference();
		otherNamespaceReference.setStockItemPackagingUOM(packagingUom);
		otherNamespaceReference.setReferenceSource(otherSource);
		otherNamespaceReference.setStockReferenceCode(CODE);
		
		assertNotNull(service.saveStockItemPackagingUomReference(otherNamespaceReference).getId());
	}
	
	@Test
	public void getStockItemPackagingUomReferencesBySourceAndCode_shouldReturnTheReferenceOfTheSourceWithThatCode() {
		assertEquals(Collections.singletonList(reference),
		    service.getStockItemPackagingUomReferencesBySourceAndCode(stockSource.getUuid(), CODE));
		assertEquals(Collections.emptyList(),
		    service.getStockItemPackagingUomReferencesBySourceAndCode(stockSource.getUuid(), "UNKNOWN-CODE"));
	}
	
	@Test
	public void getStockItemPackagingUomReferencesBySourceAndCode_shouldReturnEmptyListForUnknownSource() {
		assertEquals(Collections.emptyList(),
		    service.getStockItemPackagingUomReferencesBySourceAndCode("unknown-source-uuid", CODE));
	}
	
	@Test
	public void getStockItemPackagingUomReferencesByPackagingUom_shouldReturnReferencesOfThePackagingUom() {
		assertEquals(Collections.singletonList(reference),
		    service.getStockItemPackagingUomReferencesByPackagingUom(packagingUom.getUuid(), false));
	}
	
	@Test
	public void voidStockItemPackagingUomReference_shouldVoidTheReference() {
		service.voidStockItemPackagingUomReference(reference.getUuid(), "test void");
		Context.flushSession();
		Context.clearSession();
		
		StockItemPackagingUomReference voidedReference = service
		        .getStockItemPackagingUomReferenceByUuid(reference.getUuid());
		assertTrue(voidedReference.getVoided());
		assertEquals("test void", voidedReference.getVoidReason());
	}
	
	@Test
	public void voidStockItemPackagingUomReference_shouldBeANoOpWhenAlreadyVoided() {
		service.voidStockItemPackagingUomReference(reference.getUuid(), "test void");
		Context.flushSession();
		Context.clearSession();
		
		// a second void must not append the suffix again or replace the original void reason
		service.voidStockItemPackagingUomReference(reference.getUuid(), "second void");
		Context.flushSession();
		Context.clearSession();
		
		StockItemPackagingUomReference voidedReference = service
		        .getStockItemPackagingUomReferenceByUuid(reference.getUuid());
		assertTrue(voidedReference.getVoided());
		assertEquals(CODE + " (voided " + reference.getId() + ")", voidedReference.getStockReferenceCode());
		assertEquals("test void", voidedReference.getVoidReason());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldReuseACodeVoidedInTheSameTransaction() {
		service.voidStockItemPackagingUomReference(reference.getUuid(), "moved");
		
		StockItemPackagingUomReference replacement = new StockItemPackagingUomReference();
		replacement.setStockItemPackagingUOM(packagingUom);
		replacement.setReferenceSource(stockSource);
		replacement.setStockReferenceCode(CODE);
		assertNotNull(service.saveStockItemPackagingUomReference(replacement).getId());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldAllowRecreatingAfterVoid() {
		service.voidStockItemPackagingUomReference(reference.getUuid(), "test void");
		Context.flushSession();
		Context.clearSession();
		
		// voiding releases the source/code pair, so a replacement reference can reuse it
		StockItemPackagingUomReference replacement = new StockItemPackagingUomReference();
		replacement.setStockItemPackagingUOM(packagingUom);
		replacement.setReferenceSource(stockSource);
		replacement.setStockReferenceCode(CODE);
		assertNotNull(service.saveStockItemPackagingUomReference(replacement).getId());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectDuplicateCodeWhenEditingAnExistingReference() {
		StockItemPackagingUomReference ofTheSameSource = dao
		        .getStockItemPackagingUomReferenceByUuid("40000000-0000-0000-0000-000000000003");
		
		// the duplicate check must run without flushing the pending code edit, or the database
		// unique constraint rejects it before the service's "already exists" message is raised
		ofTheSameSource.setStockReferenceCode(CODE);
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(ofTheSameSource));
		assertThat(e.getMessage(), containsString("already exists"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldUpdateAnExistingReference() {
		reference.setName("renamed");
		service.saveStockItemPackagingUomReference(reference);
		Context.flushSession();
		Context.clearSession();
		
		assertEquals("renamed", service.getStockItemPackagingUomReferenceByUuid(reference.getUuid()).getName());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectEditingAVoidedReference() {
		StockItemPackagingUomReference voidedReference = dao
		        .getStockItemPackagingUomReferenceByUuid("40000000-0000-0000-0000-000000000002");
		voidedReference.setStockReferenceCode("A-4");
		
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(voidedReference));
		assertThat(e.getMessage(), containsString("voided"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectAReferenceCodeTooLongToVoid() {
		// 235 characters is the longest code voiding can still suffix within VARCHAR(255)
		char[] longestVoidableCode = new char[235];
		Arrays.fill(longestVoidableCode, 'X');
		StockItemPackagingUomReference longest = new StockItemPackagingUomReference();
		longest.setStockItemPackagingUOM(packagingUom);
		longest.setReferenceSource(stockSource);
		longest.setStockReferenceCode(new String(longestVoidableCode));
		assertNotNull(service.saveStockItemPackagingUomReference(longest).getId());
		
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
		// a stale detached copy still claims non-voided: the guard must test the fetched row
		StockItemPackagingUOM staleCopy = new StockItemPackagingUOM();
		staleCopy.setId(dao.getStockItemPackagingUOMByUuid(VOIDED_PACKAGING_UOM_UUID).getId());
		staleCopy.setUuid(VOIDED_PACKAGING_UOM_UUID);
		staleCopy.setVoided(false);
		
		StockItemPackagingUomReference newReference = new StockItemPackagingUomReference();
		newReference.setStockItemPackagingUOM(staleCopy);
		newReference.setReferenceSource(stockSource);
		newReference.setStockReferenceCode("NMS-002");
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(newReference));
		assertThat(e.getMessage(), containsString("voided stock item packaging UOM"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectAStockSourceThatDoesNotExist() {
		// a fabricated source with a valid-looking id: the uuid existence check must catch it
		// before it dies at flush on the foreign key
		StockSource fabricated = new StockSource();
		fabricated.setId(999999);
		fabricated.setUuid("non-existent-source-uuid");
		
		StockItemPackagingUomReference newReference = new StockItemPackagingUomReference();
		newReference.setStockItemPackagingUOM(packagingUom);
		newReference.setReferenceSource(fabricated);
		newReference.setStockReferenceCode(CODE);
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(newReference));
		assertThat(e.getMessage(), containsString("Stock source is required and must exist"));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectAVoidedStockSource() {
		// the caller's copy still shows the source as active: the guard must test the fetched row
		StockSource staleCopy = new StockSource();
		staleCopy.setId(stockSourceDAO.getStockSourceByUuid(VOIDED_STOCK_SOURCE_UUID).getId());
		staleCopy.setUuid(VOIDED_STOCK_SOURCE_UUID);
		staleCopy.setVoided(false);
		
		StockItemPackagingUomReference newReference = new StockItemPackagingUomReference();
		newReference.setStockItemPackagingUOM(packagingUom);
		newReference.setReferenceSource(staleCopy);
		newReference.setStockReferenceCode("CS-001");
		APIException e = assertThrows(APIException.class, () -> service.saveStockItemPackagingUomReference(newReference));
		assertThat(e.getMessage(), containsString("voided stock source"));
	}
	
	@Test
	public void getStockItemPackagingUomReferencesBySourceAndCode_shouldExcludeReferencesOfAVoidedSource() {
		// the reference row stays active, but its code must not resolve for a voided source
		assertEquals(Collections.emptyList(),
		    service.getStockItemPackagingUomReferencesBySourceAndCode(VOIDED_STOCK_SOURCE_UUID, "OF-VOIDED-SOURCE"));
	}
	
	@Test
	public void getStockItemPackagingUomReferencesBySourceAndCode_shouldExcludeReferencesOfAVoidedPackagingUom() {
		// the REST search uses the same resolvable filter as the resolve, so a client is never
		// handed a stockItemPackagingUomUuid that stockitempackaginguom answers 404 for
		assertEquals(Collections.emptyList(),
		    service.getStockItemPackagingUomReferencesBySourceAndCode(otherSource.getUuid(), "OF-VOIDED-UNIT"));
	}
}

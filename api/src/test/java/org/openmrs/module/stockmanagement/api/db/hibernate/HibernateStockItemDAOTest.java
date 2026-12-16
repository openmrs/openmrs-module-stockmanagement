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

import java.sql.Timestamp;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Concept;
import org.openmrs.Drug;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.db.StockItemDAO;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.model.StockBatch;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUomReference;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockBatchSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemPackagingUOMSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class HibernateStockItemDAOTest extends BaseModuleContextSensitiveTest {
	
	private static final String TEST_DATA = "org/openmrs/module/stockmanagement/api/StockItemTestData.xml";
	
	private static final String CODE = "M221680001EP30T";
	
	@Autowired
	private StockItemDAO dao;
	
	@Autowired
	private StockSourceDAO stockSourceDAO;
	
	private Drug drug;
	
	private Concept concept;
	
	private Concept category;
	
	private StockItem drugItem;
	
	private StockItem conceptItem;
	
	private StockItem voidedItem;
	
	private StockItemPackagingUOM unit;
	
	private StockItemPackagingUOM unitOfConceptItem;
	
	private StockItemPackagingUOM voidedUnit;
	
	private StockBatch batch;
	
	private StockBatch batchWithoutExpiry;
	
	private StockBatch expiredBatch;
	
	private StockBatch voidedBatch;
	
	private StockBatch batchOfConceptItem;
	
	private StockItemPackagingUomReference reference;
	
	private StockItemPackagingUomReference voidedReference;
	
	@BeforeEach
	public void setup() {
		executeDataSet(TEST_DATA);
		drug = Context.getConceptService().getDrug(11);
		concept = Context.getConceptService().getConcept(5497);
		category = Context.getConceptService().getConcept(5089);
		drugItem = dao.getStockItemByUuid("10000000-0000-0000-0000-000000000001");
		conceptItem = dao.getStockItemByUuid("10000000-0000-0000-0000-000000000002");
		voidedItem = dao.getStockItemByUuid("10000000-0000-0000-0000-000000000003");
		unit = dao.getStockItemPackagingUOMByUuid("20000000-0000-0000-0000-000000000001");
		unitOfConceptItem = dao.getStockItemPackagingUOMByUuid("20000000-0000-0000-0000-000000000002");
		voidedUnit = dao.getStockItemPackagingUOMByUuid("20000000-0000-0000-0000-000000000003");
		batch = dao.getStockBatchByUuid("70000000-0000-0000-0000-000000000001");
		batchWithoutExpiry = dao.getStockBatchByUuid("70000000-0000-0000-0000-000000000002");
		expiredBatch = dao.getStockBatchByUuid("70000000-0000-0000-0000-000000000003");
		voidedBatch = dao.getStockBatchByUuid("70000000-0000-0000-0000-000000000004");
		batchOfConceptItem = dao.getStockBatchByUuid("70000000-0000-0000-0000-000000000005");
		reference = dao.getStockItemPackagingUomReferenceByUuid("40000000-0000-0000-0000-000000000001");
		voidedReference = dao.getStockItemPackagingUomReferenceByUuid("40000000-0000-0000-0000-000000000002");
	}
	
	@Test
	public void getStockItems_shouldFilterByDrugConceptAndCategory() {
		assertEquals(Collections.singletonList(drugItem), stockItemsFor(StockItemSearch.builder().drug(drug)));
		assertEquals(Collections.singletonList(conceptItem), stockItemsFor(StockItemSearch.builder().concept(concept)));
		assertEquals(Collections.singletonList(conceptItem), stockItemsFor(StockItemSearch.builder().category(category)));
	}
	
	@Test
	public void getStockItems_shouldFilterByWhetherTheStockItemHasADrug() {
		assertEquals(Collections.singletonList(drugItem), stockItemsFor(StockItemSearch.builder().isDrug(true)));
		assertEquals(Collections.singletonList(conceptItem), stockItemsFor(StockItemSearch.builder().isDrug(false)));
	}
	
	@Test
	public void getStockItems_shouldMatchAnyOfTheGivenIdsDrugsOrConcepts() {
		assertEquals(Arrays.asList(drugItem, conceptItem), stockItemsFor(StockItemSearch.builder()
		        .stockItemIds(Collections.singletonList(conceptItem.getId())).drugs(Collections.singletonList(drug))));
		assertEquals(Arrays.asList(drugItem, conceptItem), stockItemsFor(StockItemSearch.builder()
		        .stockItemIds(Collections.singletonList(drugItem.getId())).concepts(Collections.singletonList(concept))));
		assertEquals(Collections.singletonList(conceptItem),
		    stockItemsFor(StockItemSearch.builder().stockItemIds(Collections.singletonList(conceptItem.getId()))));
	}
	
	@Test
	public void getStockItems_shouldMatchNothingForAnEmptyCollection() {
		assertEquals(Collections.emptyList(), stockItemsFor(StockItemSearch.builder().uuids(Collections.emptyList())));
		assertEquals(Collections.emptyList(),
		    stockItemsFor(StockItemSearch.builder().stockItemIds(Collections.emptyList())));
		assertEquals(Collections.singletonList(drugItem), stockItemsFor(
		    StockItemSearch.builder().stockItemIds(Collections.emptyList()).drugs(Collections.singletonList(drug))));
		assertEquals(Collections.emptyList(), dao.getStockItemPackagingUOMs(
		    StockItemPackagingUOMSearch.builder().stockItemIds(Collections.emptyList()).build(), null, null));
		assertEquals(Collections.emptyList(),
		    dao.getStockBatches(StockBatchSearch.builder().stockBatchIds(Collections.emptyList()).build()));
	}
	
	@Test
	public void getStockItems_shouldFilterByUuid() {
		assertEquals(Collections.singletonList(conceptItem),
		    stockItemsFor(StockItemSearch.builder().uuids(Collections.singletonList(conceptItem.getUuid()))));
	}
	
	@Test
	public void getStockItems_shouldReturnVoidedStockItemsOnlyWhenAsked() {
		assertEquals(Arrays.asList(drugItem, conceptItem), stockItemsFor(StockItemSearch.builder()));
		assertEquals(Arrays.asList(drugItem, conceptItem, voidedItem),
		    stockItemsFor(StockItemSearch.builder().includeVoided(true)));
	}
	
	@Test
	public void getStockItems_shouldReturnTheRequestedPageInTheOrderStockItemsWereCreated() {
		StockItemSearch search = StockItemSearch.builder().includeVoided(true).build();
		
		assertEquals(Collections.singletonList(conceptItem), dao.getStockItems(search, 1, 1));
		assertEquals(Arrays.asList(conceptItem, voidedItem), dao.getStockItems(search, 1, null));
	}
	
	@Test
	public void countStockItems_shouldCountEveryStockItemTheSearchMatches() {
		assertEquals(2, dao.countStockItems(StockItemSearch.builder().build()));
		assertEquals(3, dao.countStockItems(StockItemSearch.builder().includeVoided(true).build()));
		assertEquals(1, dao.countStockItems(StockItemSearch.builder().drug(drug).build()));
	}
	
	@Test
	public void getStockItemPackagingUOMs_shouldFilterByStockItem() {
		assertEquals(Collections.singletonList(unit),
		    dao.getStockItemPackagingUOMs(
		        StockItemPackagingUOMSearch.builder().stockItemIds(Collections.singletonList(drugItem.getId())).build(),
		        null, null));
		assertEquals(Collections.singletonList(unitOfConceptItem), dao.getStockItemPackagingUOMs(
		    StockItemPackagingUOMSearch.builder().stockItemUuids(Collections.singletonList(conceptItem.getUuid())).build(),
		    null, null));
		assertEquals(Collections.singletonList(unitOfConceptItem),
		    dao.getStockItemPackagingUOMs(
		        StockItemPackagingUOMSearch.builder().uuids(Collections.singletonList(unitOfConceptItem.getUuid())).build(),
		        null, null));
	}
	
	@Test
	public void getStockItemPackagingUOMs_shouldReturnVoidedPackagingUnitsOnlyWhenAsked() {
		assertEquals(Arrays.asList(unit, unitOfConceptItem),
		    dao.getStockItemPackagingUOMs(StockItemPackagingUOMSearch.builder().build(), null, null));
		assertEquals(Arrays.asList(unit, unitOfConceptItem, voidedUnit),
		    dao.getStockItemPackagingUOMs(StockItemPackagingUOMSearch.builder().includeVoided(true).build(), null, null));
		assertEquals(3, dao.countStockItemPackagingUOMs(StockItemPackagingUOMSearch.builder().includeVoided(true).build()));
	}
	
	@Test
	public void getStockBatch_shouldMatchTheBatchNumberAndTheExpiryDate() {
		Date expiration = Timestamp.valueOf("2099-01-01 00:00:00");
		
		assertEquals(batch, dao.getStockBatch(drugItem, "bn-1", expiration));
		assertNull(dao.getStockBatch(drugItem, "BN-1", null));
		assertNull(dao.getStockBatch(conceptItem, "BN-1", expiration));
		assertEquals(batchWithoutExpiry, dao.getStockBatch(drugItem, "bn-2", null));
	}
	
	@Test
	public void getStockBatches_shouldFilterByStockItemAndIds() {
		assertEquals(Collections.singletonList(batchOfConceptItem),
		    dao.getStockBatches(StockBatchSearch.builder().stockItem(conceptItem).build()));
		assertEquals(Collections.singletonList(batchWithoutExpiry), dao.getStockBatches(
		    StockBatchSearch.builder().stockBatchIds(Collections.singletonList(batchWithoutExpiry.getId())).build()));
	}
	
	@Test
	public void getStockBatches_shouldLeaveOutExpiredAndVoidedBatchesUnlessAsked() {
		assertEquals(Arrays.asList(batch, batchWithoutExpiry, batchOfConceptItem),
		    dao.getStockBatches(StockBatchSearch.builder().excludeExpired(true).build()));
		assertEquals(Arrays.asList(batch, batchWithoutExpiry, expiredBatch, batchOfConceptItem),
		    dao.getStockBatches(StockBatchSearch.builder().build()));
		assertEquals(Arrays.asList(batch, batchWithoutExpiry, expiredBatch, voidedBatch, batchOfConceptItem),
		    dao.getStockBatches(StockBatchSearch.builder().includeVoided(true).build()));
	}
	
	@Test
	public void getStockItemPackagingUomReferences_shouldReturnVoidedReferencesOfAPackagingUnitOnlyWhenAsked() {
		assertEquals(Collections.singletonList(reference), dao.getStockItemPackagingUomReferences(unit, false));
		assertEquals(Arrays.asList(reference, voidedReference), dao.getStockItemPackagingUomReferences(unit, true));
	}
	
	@Test
	public void getStockItemPackagingUomReferences_shouldOnlyReturnReferencesOfTheGivenSourceAndCode() {
		StockSource stockSource = stockSourceDAO.getStockSourceByUuid("50000000-0000-0000-0000-000000000001");
		
		assertEquals(Collections.singletonList(reference), dao.getStockItemPackagingUomReferences(stockSource, CODE));
	}
	
	private List<StockItem> stockItemsFor(StockItemSearch.StockItemSearchBuilder search) {
		return dao.getStockItems(search.build(), null, null);
	}
}

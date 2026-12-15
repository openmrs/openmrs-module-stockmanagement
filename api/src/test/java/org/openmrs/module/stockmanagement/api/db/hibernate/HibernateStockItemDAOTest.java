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

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import org.apache.commons.lang3.time.DateUtils;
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
	
	@BeforeEach
	public void setup() {
		drug = Context.getConceptService().getDrug(3);
		concept = Context.getConceptService().getConcept(5497);
		category = Context.getConceptService().getConcept(5089);
		
		drugItem = saveStockItem(drug, drug.getConcept(), null, false);
		conceptItem = saveStockItem(null, concept, category, false);
		voidedItem = saveStockItem(Context.getConceptService().getDrug(2), Context.getConceptService().getConcept(3), null,
		    true);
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
		StockItem byId = saveStockItem(null, category, null, false);
		
		assertEquals(Arrays.asList(drugItem, conceptItem, byId),
		    stockItemsFor(StockItemSearch.builder().stockItemIds(Collections.singletonList(byId.getId()))
		            .drugs(Collections.singletonList(drug)).concepts(Collections.singletonList(concept))));
		assertEquals(Collections.singletonList(byId),
		    stockItemsFor(StockItemSearch.builder().stockItemIds(Collections.singletonList(byId.getId()))));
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
		StockItemPackagingUOM box = savePackagingUom(drugItem, category, false);
		StockItemPackagingUOM strip = savePackagingUom(conceptItem, category, false);
		
		assertEquals(Collections.singletonList(box),
		    dao.getStockItemPackagingUOMs(
		        StockItemPackagingUOMSearch.builder().stockItemIds(Collections.singletonList(drugItem.getId())).build(),
		        null, null));
		assertEquals(Collections.singletonList(strip), dao.getStockItemPackagingUOMs(
		    StockItemPackagingUOMSearch.builder().stockItemUuids(Collections.singletonList(conceptItem.getUuid())).build(),
		    null, null));
		assertEquals(Collections.singletonList(strip), dao.getStockItemPackagingUOMs(
		    StockItemPackagingUOMSearch.builder().uuids(Collections.singletonList(strip.getUuid())).build(), null, null));
	}
	
	@Test
	public void getStockItemPackagingUOMs_shouldReturnVoidedPackagingUnitsOnlyWhenAsked() {
		StockItemPackagingUOM box = savePackagingUom(drugItem, category, false);
		StockItemPackagingUOM voidedBox = savePackagingUom(drugItem, concept, true);
		
		assertEquals(Collections.singletonList(box),
		    dao.getStockItemPackagingUOMs(StockItemPackagingUOMSearch.builder().build(), null, null));
		assertEquals(Arrays.asList(box, voidedBox),
		    dao.getStockItemPackagingUOMs(StockItemPackagingUOMSearch.builder().includeVoided(true).build(), null, null));
		assertEquals(2, dao.countStockItemPackagingUOMs(StockItemPackagingUOMSearch.builder().includeVoided(true).build()));
	}
	
	@Test
	public void getStockBatch_shouldMatchTheBatchNumberIgnoringCaseAndTheExpiryDate() {
		Date expiration = DateUtils.truncate(DateUtils.addDays(new Date(), 30), java.util.Calendar.DATE);
		StockBatch batch = saveStockBatch(drugItem, "Bn-1", expiration, false);
		StockBatch neverExpires = saveStockBatch(drugItem, "BN-2", null, false);
		
		assertEquals(batch, dao.getStockBatch(drugItem, "bN-1", expiration));
		assertNull(dao.getStockBatch(drugItem, "BN-1", null));
		assertNull(dao.getStockBatch(conceptItem, "BN-1", expiration));
		assertEquals(neverExpires, dao.getStockBatch(drugItem, "bn-2", null));
	}
	
	@Test
	public void getStockBatches_shouldFilterByStockItemAndIds() {
		StockBatch batch = saveStockBatch(drugItem, "BN-1", null, false);
		StockBatch otherItemBatch = saveStockBatch(conceptItem, "BN-2", null, false);
		
		assertEquals(Collections.singletonList(batch),
		    dao.getStockBatches(StockBatchSearch.builder().stockItem(drugItem).build()));
		assertEquals(Collections.singletonList(otherItemBatch), dao.getStockBatches(
		    StockBatchSearch.builder().stockBatchIds(Collections.singletonList(otherItemBatch.getId())).build()));
	}
	
	@Test
	public void getStockBatches_shouldLeaveOutExpiredAndVoidedBatchesUnlessAsked() {
		StockBatch current = saveStockBatch(drugItem, "BN-1", DateUtils.addDays(new Date(), 30), false);
		StockBatch neverExpires = saveStockBatch(drugItem, "BN-2", null, false);
		StockBatch expired = saveStockBatch(drugItem, "BN-3", DateUtils.addDays(new Date(), -30), false);
		StockBatch voided = saveStockBatch(drugItem, "BN-4", null, true);
		
		assertEquals(Arrays.asList(current, neverExpires),
		    dao.getStockBatches(StockBatchSearch.builder().excludeExpired(true).build()));
		assertEquals(Arrays.asList(current, neverExpires, expired), dao.getStockBatches(StockBatchSearch.builder().build()));
		assertEquals(Arrays.asList(current, neverExpires, expired, voided),
		    dao.getStockBatches(StockBatchSearch.builder().includeVoided(true).build()));
	}
	
	@Test
	public void getStockItemPackagingUomReferences_shouldReturnVoidedReferencesOfAPackagingUnitOnlyWhenAsked() {
		StockItemPackagingUOM box = savePackagingUom(drugItem, category, false);
		StockSource stockSource = saveStockSource("Medical Stores", "NMS");
		StockItemPackagingUomReference reference = saveReference(box, stockSource, "A-1", false);
		StockItemPackagingUomReference voided = saveReference(box, stockSource, "A-2", true);
		saveReference(savePackagingUom(conceptItem, category, false), stockSource, "A-3", false);
		
		assertEquals(Collections.singletonList(reference), dao.getStockItemPackagingUomReferences(box, false));
		assertEquals(Arrays.asList(reference, voided), dao.getStockItemPackagingUomReferences(box, true).stream()
		        .sorted((a, b) -> a.getId().compareTo(b.getId())).collect(Collectors.toList()));
	}
	
	@Test
	public void getStockItemPackagingUomReferences_shouldOnlyReturnReferencesOfTheGivenSourceAndCode() {
		StockItemPackagingUOM box = savePackagingUom(drugItem, category, false);
		StockSource stockSource = saveStockSource("Medical Stores", "NMS");
		StockSource otherSource = saveStockSource("Joint Stores", "JMS");
		StockItemPackagingUomReference reference = saveReference(box, stockSource, "A-1", false);
		saveReference(box, otherSource, "A-1", false);
		saveReference(box, stockSource, "A-2", false);
		
		assertEquals(Collections.singletonList(reference), dao.getStockItemPackagingUomReferences(stockSource, "A-1"));
	}
	
	private List<StockItem> stockItemsFor(StockItemSearch.StockItemSearchBuilder search) {
		return dao.getStockItems(search.build(), null, null);
	}
	
	private StockItem saveStockItem(Drug drug, Concept concept, Concept category, boolean voided) {
		StockItem stockItem = new StockItem();
		stockItem.setDrug(drug);
		stockItem.setConcept(concept);
		stockItem.setIsDrug(drug != null);
		stockItem.setHasExpiration(false);
		stockItem.setCategory(category);
		stockItem.setVoided(voided);
		return dao.saveStockItem(stockItem);
	}
	
	private StockItemPackagingUOM savePackagingUom(StockItem stockItem, Concept unit, boolean voided) {
		StockItemPackagingUOM packagingUom = new StockItemPackagingUOM();
		packagingUom.setStockItem(stockItem);
		packagingUom.setPackagingUom(unit);
		packagingUom.setFactor(BigDecimal.TEN);
		packagingUom.setVoided(voided);
		return dao.saveStockItemPackagingUOM(packagingUom);
	}
	
	private StockBatch saveStockBatch(StockItem stockItem, String batchNo, Date expiration, boolean voided) {
		StockBatch stockBatch = new StockBatch();
		stockBatch.setStockItem(stockItem);
		stockBatch.setBatchNo(batchNo);
		stockBatch.setExpiration(expiration);
		stockBatch.setVoided(voided);
		return dao.saveStockBatch(stockBatch);
	}
	
	private StockSource saveStockSource(String name, String acronym) {
		StockSource stockSource = new StockSource();
		stockSource.setName(name);
		stockSource.setAcronym(acronym);
		stockSource.setSourceType(category);
		return stockSourceDAO.saveStockSource(stockSource);
	}
	
	private StockItemPackagingUomReference saveReference(StockItemPackagingUOM packagingUom, StockSource stockSource,
	        String code, boolean voided) {
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode(code);
		reference.setVoided(voided);
		return dao.saveStockItemPackagingUomReference(reference);
	}
}

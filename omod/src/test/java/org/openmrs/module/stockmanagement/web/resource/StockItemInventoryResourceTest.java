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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.openmrs.module.stockmanagement.api.PartyService;
import org.openmrs.module.stockmanagement.api.StockItemService;
import org.openmrs.module.stockmanagement.api.StockManagementService;
import org.openmrs.module.stockmanagement.api.dto.StockInventoryResult;
import org.openmrs.module.stockmanagement.api.dto.StockItemInventory;
import org.openmrs.module.stockmanagement.api.dto.StockItemInventorySearchFilter;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockBatch;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.search.PartySearch;
import org.openmrs.module.stockmanagement.web.StockInventoryPageableResult;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.web.test.jupiter.BaseModuleWebContextSensitiveTest;

public class StockItemInventoryResourceTest extends BaseModuleWebContextSensitiveTest {
	
	// Locations of core's standard test dataset
	private static final String UNKNOWN_LOCATION_UUID = "8d6c993e-c2cc-11de-8d13-0010c6dffd0f";
	
	private static final String XANADU_UUID = "9356400c-a5a2-4532-8f2b-2361b3446eb8";
	
	private StockItemInventoryResource resource;
	
	private StockManagementService service;
	
	private StockItemService stockItemService;
	
	@BeforeEach
	public void setup() throws Exception {
		initializeInMemoryDatabase();
		resource = new StockItemInventoryResource();
		service = mock(StockManagementService.class);
		resource.setStockManagementService(service);
		stockItemService = mock(StockItemService.class);
		resource.setStockItemService(stockItemService);
		lenient().when(service.getStockInventory(any(StockItemInventorySearchFilter.class)))
		        .thenReturn(new StockInventoryResult(new ArrayList<>(), 0));
	}
	
	@Test
	public void doSearch_shouldSearchAllItemsWithPagingWhenNoItemFilterIsGiven() {
		RequestContext context = contextWith(Collections.emptyMap());
		
		PageableResult result = resource.doSearch(context);
		
		assertTrue(result instanceof StockInventoryPageableResult);
		StockItemInventorySearchFilter filter = capturedFilter();
		assertFalse(filter.isRequireItemGroupFilters());
		assertTrue(filter.getItemGroupFilters().isEmpty());
		assertEquals(context.getStartIndex(), filter.getStartIndex());
		assertEquals(context.getLimit(), filter.getLimit());
	}
	
	@Test
	public void doSearch_shouldReturnEmptyResultForNonNumericDrugId() {
		PageableResult result = resource.doSearch(contextWith(Collections.singletonMap("drugId", "abc")));
		
		assertFalse(result instanceof StockInventoryPageableResult);
		verify(service, never()).getStockInventory(any(StockItemInventorySearchFilter.class));
	}
	
	@Test
	public void doSearch_shouldReturnEmptyResultForNonNumericConceptId() {
		PageableResult result = resource.doSearch(contextWith(Collections.singletonMap("conceptId", "abc")));
		
		assertFalse(result instanceof StockInventoryPageableResult);
		verify(service, never()).getStockInventory(any(StockItemInventorySearchFilter.class));
	}
	
	@Test
	public void doSearch_shouldNotPagePerItemSearchesUnlessPagingIsRequested() {
		StockItem stockItem = new StockItem();
		stockItem.setId(1);
		when(stockItemService.getStockItemByUuid("item-uuid")).thenReturn(stockItem);
		RequestContext context = contextWith(Collections.singletonMap("stockItemUuid", "item-uuid"));
		
		resource.doSearch(context);
		
		StockItemInventorySearchFilter filter = capturedFilter();
		assertTrue(filter.isRequireItemGroupFilters());
		assertEquals(1, filter.getItemGroupFilters().size());
		assertEquals(Integer.valueOf(1), filter.getItemGroupFilters().get(0).getStockItemId());
		assertNull(filter.getStartIndex());
		assertNull(filter.getLimit());
	}
	
	@Test
	public void doSearch_shouldPagePerItemSearchWhenLimitIsRequested() {
		StockItem stockItem = new StockItem();
		stockItem.setId(1);
		when(stockItemService.getStockItemByUuid("item-uuid")).thenReturn(stockItem);
		Map<String, String> params = new HashMap<>();
		params.put("stockItemUuid", "item-uuid");
		params.put("limit", "2");
		RequestContext context = contextWith(params);
		context.setLimit(2);
		
		resource.doSearch(context);
		
		StockItemInventorySearchFilter filter = capturedFilter();
		assertEquals(Integer.valueOf(0), filter.getStartIndex());
		assertEquals(Integer.valueOf(2), filter.getLimit());
	}
	
	@Test
	public void doSearch_shouldPreserveExactRowOffset() {
		Map<String, String> params = new HashMap<>();
		params.put("startIndex", "1");
		params.put("limit", "2");
		RequestContext context = contextWith(params);
		context.setStartIndex(1);
		context.setLimit(2);
		
		resource.doSearch(context);
		
		StockItemInventorySearchFilter filter = capturedFilter();
		assertEquals(Integer.valueOf(1), filter.getStartIndex());
		assertEquals(Integer.valueOf(2), filter.getLimit());
	}
	
	@Test
	public void doSearch_shouldKeepFullCountWhenTotalCountIsRequestedWithPaging() {
		List<StockItemInventory> rows = new ArrayList<>();
		for (int i = 0; i < 25; i++) {
			rows.add(new StockItemInventory());
		}
		when(service.getStockInventory(any(StockItemInventorySearchFilter.class)))
		        .thenReturn(new StockInventoryResult(rows, 25));
		Map<String, String> params = new HashMap<>();
		params.put("totalBy", "StockItemOnly");
		params.put("limit", "10");
		params.put("totalCount", "true");
		RequestContext context = contextWith(params);
		context.setLimit(10);
		
		PageableResult result = resource.doSearch(context);
		
		assertTrue(result instanceof StockInventoryPageableResult);
		StockInventoryPageableResult pagedResult = (StockInventoryPageableResult) result;
		assertEquals(10, pagedResult.getPageOfResults().size());
		assertEquals(Long.valueOf(25), pagedResult.getTotalCount());
		assertTrue(pagedResult.hasMoreResults());
	}
	
	@Test
	public void doSearch_shouldPageInMemoryRowsInGroupOrder() {
		// The query behind in-memory paging has no order by, so its rows can come back in any order
		List<Integer> unorderedBatchIds = Arrays.asList(3, 1, 4, 2);
		List<StockItemInventory> rows = new ArrayList<>();
		for (Integer batchId : unorderedBatchIds) {
			StockItemInventory row = new StockItemInventory();
			row.setPartyId(1);
			row.setStockItemId(1);
			row.setStockBatchId(batchId);
			rows.add(row);
		}
		StockInventoryResult inventory = new StockInventoryResult(rows, rows.size());
		inventory.setTotals(rows);
		when(service.getStockInventory(any(StockItemInventorySearchFilter.class))).thenReturn(inventory);
		Map<String, String> params = new HashMap<>();
		params.put("totalBy", "LocationStockItemBatchNo");
		params.put("limit", "2");
		params.put("startIndex", "2");
		RequestContext context = contextWith(params);
		context.setLimit(2);
		context.setStartIndex(2);
		
		StockInventoryPageableResult result = (StockInventoryPageableResult) resource.doSearch(context);
		
		assertEquals(Arrays.asList(3, 4), batchIds(result.getPageOfResults()));
		assertEquals(unorderedBatchIds, batchIds(inventory.getTotals()));
	}
	
	@Test
	public void doSearch_shouldNotCapPerItemSearchWhenOnlyTotalCountIsRequested() {
		StockItem stockItem = new StockItem();
		stockItem.setId(1);
		when(stockItemService.getStockItemByUuid("item-uuid")).thenReturn(stockItem);
		Map<String, String> params = new HashMap<>();
		params.put("stockItemUuid", "item-uuid");
		params.put("totalCount", "true");
		RequestContext context = contextWith(params);
		
		PageableResult result = resource.doSearch(context);
		
		StockItemInventorySearchFilter filter = capturedFilter();
		assertNull(filter.getStartIndex());
		assertNull(filter.getLimit());
		assertTrue(result instanceof StockInventoryPageableResult);
	}
	
	@Test
	public void doSearch_shouldKeepPartyRestrictionWhenNoItemFilterIsGiven() {
		Party party = new Party();
		party.setId(7);
		PartyService partyService = mock(PartyService.class);
		when(partyService.getPartyByUuid("party-uuid")).thenReturn(party);
		resource.setPartyService(partyService);
		
		resource.doSearch(contextWith(Collections.singletonMap("partyUuid", "party-uuid")));
		
		StockItemInventorySearchFilter filter = capturedFilter();
		assertFalse(filter.isRequireItemGroupFilters());
		assertEquals(Arrays.asList(7), filter.getUnRestrictedPartyIds());
	}
	
	@Test
	public void doSearch_shouldKeepBatchRestrictionWhenNoItemFilterIsGiven() {
		StockBatch batch = new StockBatch();
		batch.setId(11);
		when(stockItemService.getStockBatchByUuid("batch-uuid")).thenReturn(batch);
		
		resource.doSearch(contextWith(Collections.singletonMap("stockBatchUuid", "batch-uuid")));
		
		StockItemInventorySearchFilter filter = capturedFilter();
		assertTrue(filter.isRequireItemGroupFilters());
		assertEquals(1, filter.getItemGroupFilters().size());
		assertEquals(Integer.valueOf(11), filter.getItemGroupFilters().get(0).getFirstStockBatchId());
	}
	
	@Test
	public void doSearch_shouldReturnEmptyResultForAnUnknownEmptyBatchLocation() {
		resource.setPartyService(partyServiceWithADispensary());
		Map<String, String> params = new HashMap<>();
		params.put("dispenseLocationUuid", UNKNOWN_LOCATION_UUID);
		params.put("emptyBatch", "true");
		params.put("emptyBatchLocationUuid", "unknown");
		
		PageableResult result = resource.doSearch(contextWith(params));
		
		assertFalse(result instanceof StockInventoryPageableResult);
		verify(service, never()).getStockInventory(any(StockItemInventorySearchFilter.class));
	}
	
	@Test
	public void doSearch_shouldReturnEmptyResultForAnEmptyBatchLocationWithoutAParty() {
		resource.setPartyService(partyServiceWithADispensary());
		Map<String, String> params = new HashMap<>();
		params.put("dispenseLocationUuid", UNKNOWN_LOCATION_UUID);
		params.put("emptyBatch", "true");
		params.put("emptyBatchLocationUuid", XANADU_UUID);
		
		PageableResult result = resource.doSearch(contextWith(params));
		
		assertFalse(result instanceof StockInventoryPageableResult);
		verify(service, never()).getStockInventory(any(StockItemInventorySearchFilter.class));
	}
	
	private PartyService partyServiceWithADispensary() {
		Party dispensary = new Party();
		dispensary.setId(7);
		PartyService partyService = mock(PartyService.class);
		when(partyService.getParties(any(PartySearch.class))).thenReturn(Collections.singletonList(dispensary));
		return partyService;
	}
	
	private List<Integer> batchIds(List<StockItemInventory> rows) {
		List<Integer> ids = new ArrayList<>();
		for (StockItemInventory row : rows) {
			ids.add(row.getStockBatchId());
		}
		return ids;
	}
	
	private RequestContext contextWith(Map<String, String> params) {
		HttpServletRequest request = mock(HttpServletRequest.class);
		when(request.getParameter(anyString())).thenAnswer(invocation -> params.get(invocation.getArgument(0)));
		RequestContext context = new RequestContext();
		context.setRequest(request);
		return context;
	}
	
	private StockItemInventorySearchFilter capturedFilter() {
		ArgumentCaptor<StockItemInventorySearchFilter> captor = ArgumentCaptor
		        .forClass(StockItemInventorySearchFilter.class);
		verify(service).getStockInventory(captor.capture());
		return captor.getValue();
	}
}

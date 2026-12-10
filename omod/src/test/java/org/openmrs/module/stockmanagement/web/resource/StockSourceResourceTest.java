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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.Test;
import org.openmrs.Concept;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.StockSourceService;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.module.webservices.rest.web.resource.impl.BasePageableResult;
import org.openmrs.web.test.BaseModuleWebContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;

public class StockSourceResourceTest extends BaseModuleWebContextSensitiveTest {
	
	@Autowired
	private StockSourceService stockSourceService;
	
	private final StockSourceResource resource = new StockSourceResource();
	
	@Test
	public void delete_shouldVoidTheStockSourceAndTheOnesListedInIds() {
		StockSource first = save("Medical Stores", 3);
		StockSource second = save("Alpha Pharmacy", 3);
		StockSource untouched = save("Central Depot", 3);
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setParameter("ids", second.getUuid() + ",no-such-uuid");
		
		resource.delete(first.getUuid(), "closed", contextFor(request));
		
		assertTrue(first.getVoided());
		assertTrue(second.getVoided());
		assertEquals("closed", second.getVoidReason());
		assertFalse(untouched.getVoided());
	}
	
	@Test
	public void search_shouldFilterByTextAndSourceType() {
		save("Medical Stores", 3);
		save("Medical Donor", 5089);
		save("Central Depot", 5089);
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setParameter("q", "medical");
		request.setParameter("sourceTypeUuid", Context.getConceptService().getConcept(5089).getUuid());
		
		assertEquals(Collections.singletonList("Medical Donor"), namesIn(resource.doSearch(contextFor(request))));
	}
	
	@Test
	public void search_shouldFindNothingForAnUnknownSourceType() {
		save("Medical Stores", 3);
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setParameter("sourceTypeUuid", "no-such-uuid");
		
		assertEquals(Collections.emptyList(), namesIn(resource.doSearch(contextFor(request))));
	}
	
	private StockSource save(String name, int sourceTypeId) {
		Concept sourceType = Context.getConceptService().getConcept(sourceTypeId);
		StockSource stockSource = new StockSource();
		stockSource.setName(name);
		stockSource.setAcronym(name);
		stockSource.setSourceType(sourceType);
		return stockSourceService.saveStockSource(stockSource);
	}
	
	private RequestContext contextFor(MockHttpServletRequest request) {
		RequestContext context = new RequestContext();
		context.setRequest(request);
		return context;
	}
	
	@SuppressWarnings("unchecked")
	private List<String> namesIn(PageableResult result) {
		List<StockSource> stockSources = ((BasePageableResult<StockSource>) result).getPageOfResults();
		return stockSources.stream().map(StockSource::getName).collect(Collectors.toList());
	}
}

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

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.openmrs.api.context.Context;
import org.openmrs.api.db.hibernate.DbSessionFactory;
import org.openmrs.module.stockmanagement.EntityUtil;
import org.openmrs.module.stockmanagement.api.dao.StockManagementDao;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.module.webservices.rest.web.resource.impl.AlreadyPaged;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.api.ValidationException;
import org.openmrs.module.stockmanagement.api.dto.StockItemPackagingUOMDTO;
import org.openmrs.web.test.jupiter.BaseModuleWebContextSensitiveTest;

/**
 * Proves that {@link StockItemPackagingUOMResource#save} runs the StockItemPackagingUOMValidator
 * explicitly: webservices.rest 3.x no longer invokes it implicitly, and without it a packaging unit
 * with a zero or negative factor saved with a 201.
 */
public class StockItemPackagingUOMResourceTest extends BaseModuleWebContextSensitiveTest {
	
	private final StockItemPackagingUOMResource resource = new StockItemPackagingUOMResource();
	
	@BeforeEach
	public void setup() throws Exception {
		initializeInMemoryDatabase();
	}
	
	@Test
	public void save_shouldRejectAPackagingUomWithANonPositiveFactor() {
		StockItemPackagingUOMDTO dto = new StockItemPackagingUOMDTO();
		dto.setPackagingUomUuid("some-packaging-uom-uuid");
		dto.setFactor(BigDecimal.ZERO);
		
		assertThrows(ValidationException.class, () -> resource.save(dto));
	}
	
	@Autowired
	private DbSessionFactory sessionFactory;
	
	@Test
	@SuppressWarnings("unchecked")
	public void search_shouldTreatStartIndexAsRowOffset() throws Exception {
		executeDataSet(EntityUtil.STOCK_MANAGEMENT_DATA_SET);
		StockManagementDao dao = new StockManagementDao();
		dao.setSessionFactory(sessionFactory);
		EntityUtil eu = new EntityUtil(Context.getConceptService().getDrug(3), Context.getUserService().getUser(501),
		        Context.getLocationService().getLocation(1), Context.getUserService().getRole("Provider"),
		        Context.getConceptService().getDrug(3).getConcept(), Context.getPatientService().getPatient(2));
		for (int i = 0; i < 3; i++) {
			StockItemPackagingUOM packagingUom = eu.newStockItemPackagingUOM(dao);
			packagingUom.setVoided(false);
			dao.saveStockItemPackagingUOM(packagingUom);
		}
		List<String> allUuids = uuidsIn(resource.doSearch(contextFor(0, 50)));
		assertTrue(allUuids.size() >= 3);
		
		assertEquals(allUuids.subList(1, 3), uuidsIn(resource.doSearch(contextFor(1, 2))));
		
		List<String> walkedUuids = new ArrayList<>();
		int startIndex = 0;
		AlreadyPaged<StockItemPackagingUOMDTO> page;
		do {
			page = (AlreadyPaged<StockItemPackagingUOMDTO>) resource.doSearch(contextFor(startIndex, 2));
			walkedUuids.addAll(uuidsIn(page));
			// the REST next link points at startIndex + limit
			startIndex += 2;
		} while (page.hasMoreResults());
		assertEquals(allUuids, walkedUuids);
	}
	
	private RequestContext contextFor(int startIndex, int limit) {
		RequestContext context = new RequestContext();
		context.setRequest(new MockHttpServletRequest());
		context.setStartIndex(startIndex);
		context.setLimit(limit);
		return context;
	}
	
	@SuppressWarnings("unchecked")
	private List<String> uuidsIn(PageableResult result) {
		return ((AlreadyPaged<StockItemPackagingUOMDTO>) result).getPageOfResults().stream()
		        .map(StockItemPackagingUOMDTO::getUuid).collect(Collectors.toList());
	}
}

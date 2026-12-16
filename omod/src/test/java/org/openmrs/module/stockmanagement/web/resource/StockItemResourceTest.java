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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.Arrays;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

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
import org.openmrs.module.stockmanagement.api.model.StockItem;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.api.ValidationException;
import org.openmrs.module.stockmanagement.api.StockManagementException;
import org.openmrs.module.stockmanagement.api.StockManagementService;
import org.openmrs.module.webservices.rest.web.response.IllegalRequestException;
import org.openmrs.module.webservices.rest.web.v1_0.controller.BaseRestController;
import org.openmrs.module.stockmanagement.api.dto.StockItemDTO;
import org.openmrs.web.test.jupiter.BaseModuleWebContextSensitiveTest;

public class StockItemResourceTest extends BaseModuleWebContextSensitiveTest {
	
	private final StockItemResource resource = new StockItemResource();
	
	@BeforeEach
	public void setup() throws Exception {
		initializeInMemoryDatabase();
	}
	
	@Test
	public void save_shouldRejectAReorderLevelWithoutAUnit() {
		StockItemDTO dto = newStockItem();
		dto.setReorderLevel(BigDecimal.ONE);
		
		ValidationException exception = assertThrows(ValidationException.class, () -> resource.save(dto));
		
		assertNotNull(exception.getErrors().getFieldError("reorderLevel"));
	}
	
	@Test
	public void save_shouldRejectANegativeReorderLevel() {
		StockItemDTO dto = newStockItem();
		dto.setReorderLevel(BigDecimal.ONE.negate());
		dto.setReorderLevelUoMUuid("some-packaging-uom-uuid");
		
		ValidationException exception = assertThrows(ValidationException.class, () -> resource.save(dto));
		
		assertNotNull(exception.getErrors().getFieldError("reorderLevel"));
	}
	
	@Test
	public void save_shouldReturnBadRequestForBusinessFailuresWithASafeMessage() throws Exception {
		StockManagementService service = mock(StockManagementService.class);
		resource.setStockManagementService(service);
		for (String message : Arrays.asList("Invalid stock item", null, "", " ")) {
			doThrow(new StockManagementException(message)).when(service).saveStockItem(any(StockItemDTO.class));
			
			IllegalRequestException exception = assertThrows(IllegalRequestException.class,
			    () -> resource.save(newStockItem()));
			
			assertEquals(message == null || message.trim().isEmpty() ? "Unable to save stock item" : message,
			    exception.getMessage());
			assertNull(exception.getCause());
			exception.setStackTrace(new StackTraceElement[0]);
			HttpServletResponse response = mock(HttpServletResponse.class);
			new BaseRestController().handleException(exception, mock(HttpServletRequest.class), response);
			verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
		}
	}
	
	private StockItemDTO newStockItem() {
		StockItemDTO dto = new StockItemDTO();
		dto.setConceptUuid("some-concept-uuid");
		dto.setHasExpiration(false);
		return dto;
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
			StockItem stockItem = eu.newStockItem(dao, false);
			stockItem.setVoided(false);
			dao.saveStockItem(stockItem);
		}
		List<String> allUuids = uuidsIn(resource.doSearch(contextFor(0, 50)));
		assertTrue(allUuids.size() >= 3);
		
		assertEquals(allUuids.subList(1, 3), uuidsIn(resource.doSearch(contextFor(1, 2))));
		
		List<String> walkedUuids = new ArrayList<>();
		int startIndex = 0;
		AlreadyPaged<StockItemDTO> page;
		do {
			page = (AlreadyPaged<StockItemDTO>) resource.doSearch(contextFor(startIndex, 2));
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
		return ((AlreadyPaged<StockItemDTO>) result).getPageOfResults().stream().map(StockItemDTO::getUuid)
		        .collect(Collectors.toList());
	}
}

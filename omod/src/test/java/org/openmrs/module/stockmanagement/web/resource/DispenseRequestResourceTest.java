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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Encounter;
import org.openmrs.Order;
import org.openmrs.Patient;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.StockManagementService;
import org.openmrs.module.stockmanagement.api.dto.DispenseRequest;
import org.openmrs.module.webservices.rest.SimpleObject;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.web.test.jupiter.BaseModuleWebContextSensitiveTest;

public class DispenseRequestResourceTest extends BaseModuleWebContextSensitiveTest {
	
	private DispenseRequestResource resource;
	
	private StockManagementService service;
	
	@BeforeEach
	public void setup() throws Exception {
		initializeInMemoryDatabase();
		service = mock(StockManagementService.class);
		resource = new DispenseRequestResource();
		resource.setStockManagementService(service);
	}
	
	@Test
	public void covertToDispenseRequest_shouldThrowIllegalArgumentExceptionWhenQuantityIsNull() {
		Map<String, Object> dispenseItem = new HashMap<>();
		dispenseItem.put("quantity", null);
		
		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
		    () -> resource.covertToDispenseRequest(dispenseItem));
		assertEquals("quantity can not be null", exception.getMessage());
	}
	
	@Test
	public void covertToDispenseRequest_shouldThrowIllegalArgumentExceptionWhenQuantityIsOmitted() {
		Map<String, Object> dispenseItem = new HashMap<>();
		
		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
		    () -> resource.covertToDispenseRequest(dispenseItem));
		assertEquals("quantity can not be null", exception.getMessage());
	}
	
	@Test
	public void covertToDispenseRequest_shouldThrowIllegalArgumentExceptionWhenQuantityIsEmptyString() {
		Map<String, Object> dispenseItem = new HashMap<>();
		dispenseItem.put("quantity", "");
		
		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
		    () -> resource.covertToDispenseRequest(dispenseItem));
		assertEquals("quantity can not be null", exception.getMessage());
	}
	
	@Test
	public void covertToDispenseRequest_shouldBuildDispenseRequestWhenQuantityIsValid() {
		Patient patient = Context.getPatientService().getPatient(2);
		Encounter encounter = Context.getEncounterService().getEncounter(3);
		Order order = Context.getOrderService().getOrder(1);
		
		Map<String, Object> dispenseItem = new HashMap<>();
		dispenseItem.put("quantity", 5);
		dispenseItem.put("patient", patient.getUuid());
		dispenseItem.put("encounter", encounter.getUuid());
		dispenseItem.put("order", order.getUuid());
		dispenseItem.put("dispenseLocation", "loc-uuid");
		dispenseItem.put("stockItem", "item-uuid");
		dispenseItem.put("stockBatch", "batch-uuid");
		dispenseItem.put("stockItemPackagingUOM", "uom-uuid");
		
		DispenseRequest request = resource.covertToDispenseRequest(dispenseItem);
		assertEquals(BigDecimal.valueOf(5), request.getQuantity());
		assertEquals(patient.getPatientId(), request.getPatientId());
		assertEquals(encounter.getEncounterId(), request.getEncounterId());
		assertEquals(order.getOrderId(), request.getOrderId());
		assertEquals("loc-uuid", request.getLocationUuid());
		assertEquals("item-uuid", request.getStockItemUuid());
		assertEquals("batch-uuid", request.getStockBatchUuid());
		assertEquals("uom-uuid", request.getStockItemPackagingUOMUuid());
	}
	
	@Test
	public void create_shouldNotThrowNullPointerExceptionWhenDispenseItemsIsNull() {
		SimpleObject payload = new SimpleObject();
		payload.put("dispenseItems", null);
		
		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
		    () -> resource.create(payload, new RequestContext()));
		assertEquals("quantity can not be null", exception.getMessage());
	}
	
	@Test
	public void create_shouldProcessSingleItemWhenDispenseItemsIsNullAndSingleItemFieldsPresent() {
		Patient patient = Context.getPatientService().getPatient(2);
		Encounter encounter = Context.getEncounterService().getEncounter(3);
		Order order = Context.getOrderService().getOrder(1);
		
		SimpleObject payload = new SimpleObject();
		payload.put("dispenseItems", null);
		payload.put("quantity", 5);
		payload.put("patient", patient.getUuid());
		payload.put("encounter", encounter.getUuid());
		payload.put("order", order.getUuid());
		payload.put("dispenseLocation", "loc-uuid");
		payload.put("stockItem", "item-uuid");
		payload.put("stockBatch", "batch-uuid");
		payload.put("stockItemPackagingUOM", "uom-uuid");
		
		resource.create(payload, new RequestContext());
		verify(service).dispenseStockItems(anyList());
	}
}

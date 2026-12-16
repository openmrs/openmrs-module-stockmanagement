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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Drug;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.UserService;
import org.openmrs.api.ValidationException;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.db.StockItemDAO;
import org.openmrs.module.stockmanagement.api.dto.StockItemDTO;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.resource.impl.AlreadyPaged;
import org.openmrs.module.webservices.rest.web.response.IllegalRequestException;
import org.openmrs.web.test.jupiter.BaseModuleWebContextSensitiveTest;
import org.openmrs.util.PrivilegeConstants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;

public class StockItemResourceTest extends BaseModuleWebContextSensitiveTest {
	
	private static final String TEST_DATA = "org/openmrs/module/stockmanagement/api/StockItemTestData.xml";
	
	private static final String STOCK_ITEM_UUID = "10000000-0000-0000-0000-000000000001";
	
	private static final String PASSWORD = "TestPassword123!";
	
	private final StockItemResource resource = new StockItemResource();
	
	@Autowired
	private StockItemDAO stockItemDAO;
	
	@BeforeEach
	public void setup() throws Exception {
		initializeInMemoryDatabase();
		executeDataSet(TEST_DATA);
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
	public void save_shouldCreateAStockItemForADrugWithTheConceptOfThatDrug() {
		Drug drug = Context.getConceptService().getDrug(2);
		StockItemDTO dto = new StockItemDTO();
		dto.setDrugUuid(drug.getUuid());
		dto.setDispensingUnitUuid(drug.getConcept().getUuid());
		dto.setHasExpiration(true);
		dto.setCommonName("ASA");
		
		StockItemDTO saved = resource.save(dto);
		
		assertNotNull(saved.getUuid());
		assertEquals(drug.getUuid(), saved.getDrugUuid());
		assertEquals(drug.getConcept().getUuid(), saved.getConceptUuid());
		assertEquals(drug.getConcept().getUuid(), saved.getDispensingUnitUuid());
		assertEquals("ASA", saved.getCommonName());
	}
	
	@Test
	public void save_shouldRejectADrugThatDoesNotExist() {
		StockItemDTO dto = new StockItemDTO();
		dto.setDrugUuid("no-such-drug");
		dto.setDispensingUnitUuid("some-concept-uuid");
		dto.setHasExpiration(true);
		
		assertThrows(IllegalRequestException.class, () -> resource.save(dto));
	}
	
	@Test
	public void save_shouldRejectASecondStockItemForADrug() {
		Drug drug = Context.getConceptService().getDrug(11);
		StockItemDTO dto = new StockItemDTO();
		dto.setDrugUuid(drug.getUuid());
		dto.setDispensingUnitUuid(drug.getConcept().getUuid());
		dto.setHasExpiration(true);
		
		ValidationException exception = assertThrows(ValidationException.class, () -> resource.save(dto));
		
		assertNotNull(exception.getErrors().getFieldError("drug"));
	}
	
	@Test
	public void save_shouldUpdateAStockItemAndItsPackagingUnits() {
		StockItemPackagingUOM box = stockItemDAO.getStockItemPackagingUOMByUuid("20000000-0000-0000-0000-000000000001");
		StockItemDTO dto = resource.getByUniqueId(STOCK_ITEM_UUID);
		dto.setDispensingUnitUuid(dto.getConceptUuid());
		dto.setCommonName("Renamed");
		dto.setPurchasePrice(BigDecimal.valueOf(250));
		dto.setPurchasePriceUoMUuid(box.getUuid());
		dto.setDefaultStockOperationsUoMUuid(box.getUuid());
		
		StockItemDTO saved = resource.save(dto);
		
		assertEquals("Renamed", saved.getCommonName());
		assertEquals(box.getUuid(), saved.getPurchasePriceUoMUuid());
		assertEquals(0, BigDecimal.valueOf(250).compareTo(saved.getPurchasePrice()));
		assertEquals(box.getUuid(), saved.getDefaultStockOperationsUoMUuid());
		assertNull(saved.getReorderLevelUoMUuid());
	}
	
	@Test
	public void save_shouldSetAPreferredVendorForAUserWithoutTheStockSourcePrivilege() {
		// the stock item has a category, and a save looks its concept up
		loginWithOnly(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE,
		    PrivilegeConstants.GET_CONCEPTS);
		StockItemDTO dto = resource.getByUniqueId("10000000-0000-0000-0000-000000000002");
		dto.setPreferredVendorUuid("50000000-0000-0000-0000-000000000001");
		
		assertEquals("Medical Stores", resource.save(dto).getPreferredVendorName());
	}
	
	@Test
	public void doSearch_shouldReturnThePageAtTheGivenPageNumberAndTheTotalCount() {
		RequestContext context = new RequestContext();
		context.setRequest(new MockHttpServletRequest());
		context.setIncludeAll(true);
		context.setLimit(2);
		
		AlreadyPaged<StockItemDTO> firstPage = (AlreadyPaged<StockItemDTO>) resource.doSearch(context);
		context.setStartIndex(1);
		AlreadyPaged<StockItemDTO> secondPage = (AlreadyPaged<StockItemDTO>) resource.doSearch(context);
		
		assertEquals(2, firstPage.getPageOfResults().size());
		assertEquals(STOCK_ITEM_UUID, firstPage.getPageOfResults().get(0).getUuid());
		assertTrue(firstPage.hasMoreResults());
		assertEquals(3L, firstPage.getTotalCount());
		assertEquals(1, secondPage.getPageOfResults().size());
		assertEquals("10000000-0000-0000-0000-000000000003", secondPage.getPageOfResults().get(0).getUuid());
		assertFalse(secondPage.hasMoreResults());
		assertEquals(3L, secondPage.getTotalCount());
	}
	
	@Test
	public void doSearch_shouldFilterByDrug() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setParameter("drugUuid", Context.getConceptService().getDrug(11).getUuid());
		RequestContext context = new RequestContext();
		context.setRequest(request);
		
		AlreadyPaged<StockItemDTO> page = (AlreadyPaged<StockItemDTO>) resource.doSearch(context);
		
		assertEquals(1, page.getPageOfResults().size());
		assertEquals(STOCK_ITEM_UUID, page.getPageOfResults().get(0).getUuid());
	}
	
	private void loginWithOnly(String... privilegeNames) {
		UserService userService = Context.getUserService();
		Role role = new Role("Stock item test role", "Holds only the stock item privileges");
		for (String privilegeName : privilegeNames) {
			Privilege privilege = userService.getPrivilege(privilegeName);
			if (privilege == null) {
				privilege = userService.savePrivilege(new Privilege(privilegeName, privilegeName));
			}
			role.addPrivilege(privilege);
		}
		userService.saveRole(role);
		
		Person person = new Person();
		person.addName(new PersonName("Test", null, "User"));
		person.setGender("F");
		User user = new User(Context.getPersonService().savePerson(person));
		user.setUsername("stockitemtester");
		user.addRole(role);
		userService.createUser(user, PASSWORD);
		Context.flushSession();
		
		Context.logout();
		Context.authenticate(user.getUsername(), PASSWORD);
	}
	
	private StockItemDTO newStockItem() {
		StockItemDTO dto = new StockItemDTO();
		dto.setConceptUuid("some-concept-uuid");
		dto.setHasExpiration(false);
		return dto;
	}
}

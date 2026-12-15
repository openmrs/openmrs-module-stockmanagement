/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.nio.file.Paths;
import java.util.Collections;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.openmrs.Drug;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.db.StockItemDAO;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.model.StockBatch;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUomReference;
import org.openmrs.module.stockmanagement.api.model.StockItemReference;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockBatchSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemPackagingUOMSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Checks which privilege each stock item service method asks for.
 */
public class StockItemServicePrivilegeTest extends BaseModuleContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	private static final String CODE = "NMS-001";
	
	@Autowired
	private StockItemService service;
	
	@Autowired
	private StockItemDAO dao;
	
	@Autowired
	private StockSourceDAO stockSourceDAO;
	
	private StockItem stockItem;
	
	private StockItemPackagingUOM packagingUom;
	
	private StockSource stockSource;
	
	private StockItemReference itemReference;
	
	private StockItemPackagingUomReference packagingUomReference;
	
	private StockBatch stockBatch;
	
	@BeforeEach
	public void saveAStockItemWithAPackagingUnitReferencesAndABatch() {
		Drug drug = Context.getConceptService().getDrug(3);
		
		stockItem = new StockItem();
		stockItem.setDrug(drug);
		stockItem.setConcept(drug.getConcept());
		stockItem.setIsDrug(true);
		stockItem.setHasExpiration(false);
		dao.saveStockItem(stockItem);
		
		packagingUom = new StockItemPackagingUOM();
		packagingUom.setStockItem(stockItem);
		packagingUom.setPackagingUom(drug.getConcept());
		packagingUom.setFactor(BigDecimal.TEN);
		dao.saveStockItemPackagingUOM(packagingUom);
		
		stockSource = new StockSource();
		stockSource.setName("Medical Stores");
		stockSource.setAcronym("NMS");
		stockSource.setSourceType(drug.getConcept());
		stockSourceDAO.saveStockSource(stockSource);
		
		itemReference = new StockItemReference();
		itemReference.setStockItem(stockItem);
		itemReference.setReferenceSource(stockSource);
		itemReference.setStockReferenceCode(CODE);
		dao.saveStockItemReference(itemReference);
		
		packagingUomReference = new StockItemPackagingUomReference();
		packagingUomReference.setStockItemPackagingUOM(packagingUom);
		packagingUomReference.setReferenceSource(stockSource);
		packagingUomReference.setStockReferenceCode(CODE);
		dao.saveStockItemPackagingUomReference(packagingUomReference);
		
		stockBatch = new StockBatch();
		stockBatch.setStockItem(stockItem);
		stockBatch.setBatchNo("BN-1");
		dao.saveStockBatch(stockBatch);
		Context.flushSession();
	}
	
	@Test
	public void shouldLetAUserWithOnlyTheViewPrivilegeReadStockItems() {
		loginWithOnly(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS);
		
		assertAllowed(() -> service.getStockItemByUuid(stockItem.getUuid()));
		assertAllowed(() -> service.getStockItems(StockItemSearch.builder().build()));
		assertAllowed(() -> service.getStockItems(StockItemSearch.builder().build(), 0, 10));
		assertAllowed(() -> service.countStockItems(StockItemSearch.builder().build()));
		assertAllowed(() -> service.getStockItemPackagingUOMByUuid(packagingUom.getUuid()));
		assertAllowed(() -> service.getStockItemPackagingUOMs(StockItemPackagingUOMSearch.builder().build()));
		assertAllowed(() -> service.getStockItemPackagingUOMs(StockItemPackagingUOMSearch.builder().build(), 0, 10));
		assertAllowed(() -> service.countStockItemPackagingUOMs(StockItemPackagingUOMSearch.builder().build()));
		assertAllowed(() -> service.getStockItemReferenceByUuid(itemReference.getUuid()));
		assertAllowed(() -> service.getStockItemReferences(stockItem));
		assertAllowed(() -> service.getStockItemPackagingUomReferenceByUuid(packagingUomReference.getUuid()));
		assertAllowed(() -> service.getStockItemPackagingUomReferencesByPackagingUom(packagingUom.getUuid(), false));
		assertAllowed(() -> service.getStockItemPackagingUomReferencesBySourceAndCode(stockSource.getUuid(), CODE));
		assertAllowed(() -> service.getStockBatchByUuid(stockBatch.getUuid()));
		assertAllowed(() -> service.getStockBatches(StockBatchSearch.builder().build()));
		assertAllowed(() -> service.getDrugs(Collections.singletonList(3)));
		assertAllowed(() -> service.getConcepts(Collections.singletonList(3)));
	}
	
	@Test
	public void shouldLetAUserWithOnlyTheViewPrivilegeChangeStockItemReferencesButNothingElse() {
		loginWithOnly(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS);
		
		assertAllowed(() -> service.saveStockItemReference(itemReference));
		assertAllowed(() -> service.voidStockItemReference(itemReference, "Replaced"));
		assertRefused(() -> service.saveStockItem(stockItem));
		assertRefused(() -> service.saveStockItem(stockItem, packagingUom));
		assertRefused(() -> service.importStockItems(Paths.get("stock-items.csv"), false));
		assertRefused(() -> service.saveStockItemPackagingUOM(packagingUom));
		assertRefused(() -> service.voidStockItemPackagingUOM(packagingUom, "Replaced"));
		assertRefused(() -> service.saveStockItemPackagingUomReference(packagingUomReference));
		assertRefused(() -> service.voidStockItemPackagingUomReference(packagingUomReference.getUuid(), "Replaced"));
	}
	
	@Test
	public void shouldLetAUserWithOnlyTheMutatePrivilegeChangeButNotReadStockItems() {
		StockItem newStockItem = new StockItem();
		newStockItem.setDrug(Context.getConceptService().getDrug(11));
		newStockItem.setConcept(newStockItem.getDrug().getConcept());
		newStockItem.setIsDrug(true);
		newStockItem.setHasExpiration(false);
		loginWithOnly(Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE);
		
		assertAllowed(() -> service.saveStockItem(newStockItem));
		assertAllowed(() -> service.saveStockItem(stockItem));
		assertAllowed(() -> service.saveStockItem(stockItem, packagingUom));
		assertAllowed(() -> service.saveStockItemPackagingUOM(packagingUom));
		assertAllowed(() -> service.voidStockItemPackagingUOM(packagingUom, "Replaced"));
		assertRefused(() -> service.getStockItemByUuid(stockItem.getUuid()));
		assertRefused(() -> service.getStockItems(StockItemSearch.builder().build()));
		assertRefused(() -> service.getStockItems(StockItemSearch.builder().build(), 0, 10));
		assertRefused(() -> service.countStockItems(StockItemSearch.builder().build()));
		assertRefused(() -> service.getStockItemPackagingUOMByUuid(packagingUom.getUuid()));
		assertRefused(() -> service.getStockItemPackagingUOMs(StockItemPackagingUOMSearch.builder().build()));
		assertRefused(() -> service.getStockItemPackagingUOMs(StockItemPackagingUOMSearch.builder().build(), 0, 10));
		assertRefused(() -> service.countStockItemPackagingUOMs(StockItemPackagingUOMSearch.builder().build()));
		assertRefused(() -> service.getStockItemReferenceByUuid(itemReference.getUuid()));
		assertRefused(() -> service.getStockItemReferences(stockItem));
		assertRefused(() -> service.saveStockItemReference(itemReference));
		assertRefused(() -> service.voidStockItemReference(itemReference, "Replaced"));
		assertRefused(() -> service.getStockItemPackagingUomReferenceByUuid(packagingUomReference.getUuid()));
		assertRefused(() -> service.getStockItemPackagingUomReferencesByPackagingUom(packagingUom.getUuid(), false));
		assertRefused(() -> service.getStockItemPackagingUomReferencesBySourceAndCode(stockSource.getUuid(), CODE));
		assertRefused(() -> service.saveStockItemPackagingUomReference(packagingUomReference));
		assertRefused(() -> service.voidStockItemPackagingUomReference(packagingUomReference.getUuid(), "Replaced"));
		assertRefused(() -> service.getStockBatchByUuid(stockBatch.getUuid()));
		assertRefused(() -> service.getStockBatches(StockBatchSearch.builder().build()));
		assertRefused(() -> service.getDrugs(Collections.singletonList(3)));
		assertRefused(() -> service.getConcepts(Collections.singletonList(3)));
	}
	
	@Test
	public void shouldLetAUserWithBothPrivilegesChangePackagingUnitReferences() {
		loginWithOnly(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE);
		
		assertAllowed(() -> service.saveStockItemPackagingUomReference(packagingUomReference));
		assertAllowed(() -> service.voidStockItemPackagingUomReference(packagingUomReference.getUuid(), "Replaced"));
	}
	
	@Test
	public void shouldLetAUserWithOnlyTheStockOperationsPrivilegeReadStockBatchesButNotStockItems() {
		loginWithOnly(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS);
		
		assertAllowed(() -> service.getStockBatchByUuid(stockBatch.getUuid()));
		assertAllowed(() -> service.getStockBatches(StockBatchSearch.builder().build()));
		assertRefused(() -> service.getStockItemByUuid(stockItem.getUuid()));
	}
	
	private void assertAllowed(Executable call) {
		assertDoesNotThrow(call);
	}
	
	private void assertRefused(Executable call) {
		assertThrows(APIAuthenticationException.class, call);
	}
	
	private void loginWithOnly(String... privilegeNames) {
		UserService userService = Context.getUserService();
		Role role = new Role("Stock item test role", "Holds only the privileges under test");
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
}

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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Drug;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.dto.StockItemDTO;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUomReference;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Stock item operations look stock sources up as a step in their own work, so a user needs the
 * stock item privileges for them and not the stock source ones.
 */
public class StockSourceLookupPrivilegeTest extends BaseModuleContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	private static final String CODE = "M221680001EP30T";
	
	@Autowired
	private StockManagementService stockManagementService;
	
	@Autowired
	private StockSourceDAO stockSourceDAO;
	
	private StockItem stockItem;
	
	private StockSource stockSource;
	
	private StockItemPackagingUomReference reference;
	
	@BeforeEach
	public void saveAStockItemWithAReferenceAndLoginWithOnlyTheStockItemPrivileges() {
		Drug drug = Context.getConceptService().getDrug(3);
		
		stockItem = new StockItem();
		stockItem.setDrug(drug);
		stockItem.setConcept(drug.getConcept());
		stockItem.setIsDrug(true);
		stockItem.setHasExpiration(false);
		stockManagementService.saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = new StockItemPackagingUOM();
		packagingUom.setStockItem(stockItem);
		packagingUom.setPackagingUom(drug.getConcept());
		packagingUom.setFactor(BigDecimal.valueOf(30));
		stockManagementService.saveStockItemPackagingUOM(packagingUom);
		
		stockSource = new StockSource();
		stockSource.setName("Medical Stores");
		stockSource.setAcronym("NMS");
		stockSource.setSourceType(drug.getConcept());
		stockSourceDAO.saveStockSource(stockSource);
		
		reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode(CODE);
		reference.setName("Packaging reference");
		reference = stockManagementService.saveStockItemPackagingUomReference(reference);
		Context.flushSession();
		
		loginWithOnly(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE);
	}
	
	@AfterEach
	public void logout() {
		Context.logout();
	}
	
	@Test
	public void saveStockItem_shouldSetAPreferredVendor() {
		StockItemDTO dto = new StockItemDTO();
		dto.setUuid(stockItem.getUuid());
		dto.setHasExpiration(false);
		dto.setPreferredVendorUuid(stockSource.getUuid());
		
		assertEquals(stockSource, stockManagementService.saveStockItem(dto).getPreferredVendor());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldUpdateAReference() {
		reference.setName("Renamed reference");
		
		assertEquals("Renamed reference", stockManagementService.saveStockItemPackagingUomReference(reference).getName());
	}
	
	@Test
	public void getStockItemPackagingUomReferencesBySourceAndCode_shouldFindAReference() {
		assertEquals(1,
		    stockManagementService.getStockItemPackagingUomReferencesBySourceAndCode(stockSource.getUuid(), CODE).size());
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
}

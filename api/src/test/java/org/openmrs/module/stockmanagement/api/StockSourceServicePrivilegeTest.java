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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockSourceSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

public class StockSourceServicePrivilegeTest extends BaseModuleContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	@Autowired
	private StockSourceService stockSourceService;
	
	private StockSource stockSource;
	
	@BeforeEach
	public void saveAStockSource() {
		stockSource = new StockSource();
		stockSource.setName("Medical Stores");
		stockSource.setAcronym("NMS");
		stockSource.setSourceType(Context.getConceptService().getConcept(3));
		stockSourceService.saveStockSource(stockSource);
	}
	
	@AfterEach
	public void logout() {
		Context.logout();
	}
	
	@Test
	public void shouldLetAUserWithOnlyTheViewPrivilegeReadButNotChangeStockSources() {
		loginWithOnly(Privileges.APP_STOCKMANAGEMENT_STOCKSOURCES);
		
		assertAllowed(() -> stockSourceService.getStockSource(stockSource.getId()));
		assertAllowed(() -> stockSourceService.getStockSourceByUuid(stockSource.getUuid()));
		assertAllowed(() -> stockSourceService.getStockSources(StockSourceSearch.builder().build()));
		assertRefused(() -> stockSourceService.saveStockSource(stockSource));
		assertRefused(() -> stockSourceService.voidStockSource(stockSource, "Closed"));
	}
	
	@Test
	public void shouldLetAUserWithOnlyTheMutatePrivilegeChangeButNotReadStockSources() {
		loginWithOnly(Privileges.TASK_STOCKMANAGEMENT_STOCKSOURCES_MUTATE);
		
		assertAllowed(() -> stockSourceService.saveStockSource(stockSource));
		assertAllowed(() -> stockSourceService.voidStockSource(stockSource, "Closed"));
		assertRefused(() -> stockSourceService.getStockSource(stockSource.getId()));
		assertRefused(() -> stockSourceService.getStockSourceByUuid(stockSource.getUuid()));
		assertRefused(() -> stockSourceService.getStockSources(StockSourceSearch.builder().build()));
	}
	
	private void assertAllowed(Executable call) {
		assertDoesNotThrow(call);
	}
	
	private void assertRefused(Executable call) {
		assertThrows(APIAuthenticationException.class, call);
	}
	
	private void loginWithOnly(String privilegeName) {
		UserService userService = Context.getUserService();
		Privilege privilege = userService.getPrivilege(privilegeName);
		if (privilege == null) {
			privilege = userService.savePrivilege(new Privilege(privilegeName, privilegeName));
		}
		Role role = new Role("Stock source test role", "Holds a single privilege");
		role.addPrivilege(privilege);
		userService.saveRole(role);
		
		Person person = new Person();
		person.addName(new PersonName("Test", null, "User"));
		person.setGender("F");
		User user = new User(Context.getPersonService().savePerson(person));
		user.setUsername("stocksourcetester");
		user.addRole(role);
		userService.createUser(user, PASSWORD);
		Context.flushSession();
		
		Context.logout();
		Context.authenticate(user.getUsername(), PASSWORD);
	}
}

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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Date;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Concept;
import org.openmrs.Drug;
import org.openmrs.Location;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.EntityUtil;
import org.openmrs.module.stockmanagement.api.dto.BatchJobSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.Result;
import org.openmrs.module.stockmanagement.api.dto.SessionInfo;
import org.openmrs.module.stockmanagement.api.dto.StockOperationSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.StockRuleDTO;
import org.openmrs.module.stockmanagement.api.dto.StockRuleSearchFilter;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.openmrs.util.PrivilegeConstants;
import org.springframework.beans.factory.annotation.Autowired;

public class UserRoleScopeLookupPrivilegeTest extends BaseModuleContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	@Autowired
	private UserRoleScopeService userRoleScopeService;
	
	@Autowired
	private StockManagementService stockManagementService;
	
	private Location location;
	
	private StockItem stockItem;
	
	private StockItemPackagingUOM packagingUom;
	
	@BeforeEach
	public void setupFixture() throws Exception {
		initializeInMemoryDatabase();
		executeDataSet(EntityUtil.STOCK_MANAGEMENT_DATA_SET);
		
		location = Context.getLocationService().getLocation(1);
		stockManagementService.getOrCreatePartyByLocation(location);
		
		Drug drug = Context.getConceptService().getDrug(3);
		StockItem item = new StockItem();
		item.setDrug(drug);
		item.setConcept(drug.getConcept());
		item.setCommonName("Lookup Privilege Test Item");
		item.setHasExpiration(true);
		item.setVoided(false);
		item.setCreator(Context.getAuthenticatedUser());
		item.setDateCreated(new Date());
		stockItem = stockManagementService.saveStockItem(item);
		
		Concept packagingConcept = Context.getConceptService().getConcept(1067);
		StockItemPackagingUOM uom = new StockItemPackagingUOM();
		uom.setStockItem(stockItem);
		uom.setPackagingUom(packagingConcept);
		uom.setFactor(BigDecimal.ONE);
		uom.setVoided(false);
		uom.setCreator(Context.getAuthenticatedUser());
		uom.setDateCreated(new Date());
		packagingUom = stockManagementService.saveStockItemPackagingUOM(uom);
		
		Context.flushSession();
	}
	
	@Test
	public void shouldCheckStockOperationsAndSessionWithoutUserRoleScopesPrivilege() {
		loginScopedUserWithPrivileges(Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE);
		
		assertTrue(StockOperationType.RECEIPT.getProcessor().userCanProcess(Context.getAuthenticatedUser(), location,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertFalse(StockOperationType.STOCK_ISSUE.getProcessor().userCanProcess(Context.getAuthenticatedUser(), location,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		assertDoesNotThrow(() -> stockManagementService.findStockOperations(new StockOperationSearchFilter()));
		
		SessionInfo sessionInfo = assertDoesNotThrow(() -> userRoleScopeService.getCurrentUserSessionInfo());
		assertNotNull(sessionInfo.getPrivileges());
		assertTrue(sessionInfo.getPrivileges().stream()
		        .anyMatch(s -> location.getUuid().equals(s.getLocationUuid())
		                && StockOperationType.RECEIPT == s.getStockOperationType()
		                && Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE.equals(s.getPrivilege())));
		assertThrows(APIAuthenticationException.class,
		    () -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build()));
	}
	
	@Test
	public void shouldSaveAndFindStockRulesWithoutUserRoleScopesPrivilege() {
		loginScopedUserWithPrivileges(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE, PrivilegeConstants.GET_LOCATIONS);
		
		StockRuleDTO dto = new StockRuleDTO();
		dto.setName("Lookup privilege rule");
		dto.setLocationUuid(location.getUuid());
		dto.setStockItemUuid(stockItem.getUuid());
		dto.setStockItemPackagingUOMUuid(packagingUom.getUuid());
		dto.setQuantity(BigDecimal.TEN);
		dto.setEnabled(true);
		dto.setEvaluationFrequency(60L);
		dto.setActionFrequency(120L);
		dto.setEnableDescendants(false);
		
		StockRuleDTO savedRule = assertDoesNotThrow(() -> stockManagementService.saveStockRule(dto));
		assertNotNull(savedRule);
		assertNotNull(savedRule.getUuid());
		
		Result<StockRuleDTO> rules = assertDoesNotThrow(
		    () -> stockManagementService.findStockRules(new StockRuleSearchFilter()));
		assertTrue(rules.getData().stream().anyMatch(r -> savedRule.getUuid().equals(r.getUuid())));
		assertThrows(APIAuthenticationException.class,
		    () -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build()));
	}
	
	@Test
	public void shouldFindBatchJobsWithoutUserRoleScopesPrivilege() {
		loginScopedUserWithPrivileges(Privileges.APP_STOCKMANAGEMENT_REPORTS);
		
		assertDoesNotThrow(() -> stockManagementService.findBatchJobs(new BatchJobSearchFilter()));
		assertThrows(APIAuthenticationException.class,
		    () -> userRoleScopeService.getUserRoleScopes(UserRoleScopeSearch.builder().build()));
	}
	
	private void loginScopedUserWithPrivileges(String... privilegeNames) {
		UserService userService = Context.getUserService();
		Role role = new Role("Lookup priv role " + UUID.randomUUID().toString().substring(0, 6), "Lookup privilege test");
		for (String privilegeName : privilegeNames) {
			Privilege privilege = userService.getPrivilege(privilegeName);
			if (privilege == null) {
				privilege = userService.savePrivilege(new Privilege(privilegeName, privilegeName));
			}
			role.addPrivilege(privilege);
		}
		userService.saveRole(role);
		
		Person person = new Person();
		person.addName(new PersonName("Lookup", null, "Tester"));
		person.setGender("F");
		User user = new User(Context.getPersonService().savePerson(person));
		user.setUsername("lookup_tester_" + UUID.randomUUID().toString().substring(0, 6));
		user.addRole(role);
		user = userService.createUser(user, PASSWORD);
		
		UserRoleScope scope = new UserRoleScope();
		scope.setUser(user);
		scope.setRole(role);
		scope.setPermanent(true);
		scope.setEnabled(true);
		
		UserRoleScopeLocation scopeLocation = new UserRoleScopeLocation();
		scopeLocation.setLocation(location);
		scopeLocation.setEnableDescendants(false);
		scope.addUserRoleScopeLocation(scopeLocation);
		
		UserRoleScopeOperationType scopeOp = new UserRoleScopeOperationType();
		scopeOp.setStockOperationType(StockOperationType.RECEIPT);
		scope.addUserRoleScopeOperationType(scopeOp);
		
		userRoleScopeService.saveUserRoleScope(scope);
		Context.flushSession();
		
		Context.logout();
		Context.authenticate(user.getUsername(), PASSWORD);
	}
}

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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Drug;
import org.openmrs.Location;
import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.dto.BatchJobSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.StockOperationSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.StockRuleDTO;
import org.openmrs.module.stockmanagement.api.dto.StockRuleNotificationUser;
import org.openmrs.module.stockmanagement.api.dto.StockRuleSearchFilter;
import org.openmrs.module.stockmanagement.api.jobs.StockBatchExpiryJob;
import org.openmrs.module.stockmanagement.api.jobs.StockRuleEvaluationJob;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.openmrs.util.PrivilegeConstants;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Other stock management areas check the authenticated user's own role scopes as part of their own
 * authorization and record filtering, so a user needs only their domain privileges and not the user
 * role scope administration privileges.
 */
public class UserRoleScopeLookupPrivilegeTest extends BaseModuleContextSensitiveTest {
	
	private static final String PASSWORD = "TestPassword123!";
	
	@Autowired
	private StockManagementService stockManagementService;
	
	@Autowired
	private StockItemService stockItemService;
	
	@Autowired
	private UserRoleScopeService userRoleScopeService;
	
	private Location scopedLocation;
	
	private Location otherLocation;
	
	private StockItem stockItem;
	
	private StockItemPackagingUOM packagingUom;
	
	@BeforeEach
	public void setup() {
		scopedLocation = new Location();
		scopedLocation.setName("Scoped Store " + UUID.randomUUID());
		scopedLocation = Context.getLocationService().saveLocation(scopedLocation);
		stockManagementService.getOrCreatePartyByLocation(scopedLocation);
		
		otherLocation = new Location();
		otherLocation.setName("Other Store " + UUID.randomUUID());
		otherLocation = Context.getLocationService().saveLocation(otherLocation);
		stockManagementService.getOrCreatePartyByLocation(otherLocation);
		
		Drug drug = Context.getConceptService().getDrug(3);
		stockItem = new StockItem();
		stockItem.setDrug(drug);
		stockItem.setConcept(drug.getConcept());
		stockItem.setIsDrug(true);
		stockItem.setHasExpiration(false);
		stockItemService.saveStockItem(stockItem);
		
		packagingUom = new StockItemPackagingUOM();
		packagingUom.setStockItem(stockItem);
		packagingUom.setPackagingUom(drug.getConcept());
		packagingUom.setFactor(BigDecimal.ONE);
		stockItemService.saveStockItemPackagingUOM(packagingUom);
	}
	
	@Test
	public void operationsClerk_shouldCheckOwnPermissionsAndQueryOperationsWithoutUserRoleScopePrivileges() {
		Role clerkRole = createRole("Scoped Clerk Role", Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE);
		User clerk = createUserAndGrantScope("ops_clerk_", clerkRole, StockOperationType.RECEIPT);
		Context.flushSession();
		Context.logout();
		Context.authenticate(clerk.getUsername(), PASSWORD);
		
		assertFalse(Context.hasPrivilege(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES));
		assertTrue(StockOperationType.RECEIPT.getProcessor().userCanProcess(clerk, scopedLocation));
		assertFalse(StockOperationType.RECEIPT.getProcessor().userCanProcess(clerk, otherLocation));
		assertFalse(StockOperationType.ADJUSTMENT.getProcessor().userCanProcess(clerk, scopedLocation));
		assertEquals(0, stockManagementService.findStockOperations(new StockOperationSearchFilter()).getData().size());
		assertEquals(2, userRoleScopeService.getCurrentUserSessionInfo().getPrivileges().size());
	}
	
	@Test
	public void stockItemsUser_shouldSaveAndFindStockRulesWithoutUserRoleScopePrivileges() {
		Role itemsRole = createRole("Scoped Items Role", Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
		    Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE, PrivilegeConstants.GET_LOCATIONS);
		User itemsUser = createUserAndGrantScope("items_mgr_", itemsRole, StockOperationType.RECEIPT);
		Context.flushSession();
		Context.logout();
		Context.authenticate(itemsUser.getUsername(), PASSWORD);
		
		assertFalse(Context.hasPrivilege(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES));
		assertFalse(Context.hasPrivilege(Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE));
		StockRuleDTO ruleDto = new StockRuleDTO();
		ruleDto.setName("Low stock alert");
		ruleDto.setDescription("Reorder threshold");
		ruleDto.setStockItemUuid(stockItem.getUuid());
		ruleDto.setStockItemPackagingUOMUuid(packagingUom.getUuid());
		ruleDto.setLocationUuid(scopedLocation.getUuid());
		ruleDto.setQuantity(BigDecimal.TEN);
		ruleDto.setEnabled(true);
		ruleDto.setEnableDescendants(false);
		ruleDto.setEvaluationFrequency(60L);
		ruleDto.setActionFrequency(60L);
		ruleDto.setAlertRole(itemsRole.getRole());
		ruleDto.setNextActionDate(new Date());
		
		StockRuleDTO saved = stockManagementService.saveStockRule(ruleDto);
		assertNotNull(saved.getUuid());
		assertEquals(1, stockManagementService.findStockRules(new StockRuleSearchFilter()).getData().size());
		
		// a rule at a location outside the user's scopes can neither be created nor changed
		ruleDto.setLocationUuid(otherLocation.getUuid());
		assertThrows(StockManagementException.class, () -> stockManagementService.saveStockRule(ruleDto));
		stockManagementService.getStockRuleByUuid(saved.getUuid()).setLocation(otherLocation);
		assertThrows(StockManagementException.class, () -> stockManagementService.saveStockRule(saved));
	}
	
	@Test
	public void reportsUser_shouldFindBatchJobsWithoutUserRoleScopePrivileges() {
		Role reportsRole = createRole("Scoped Reports Role", Privileges.APP_STOCKMANAGEMENT_REPORTS);
		User reportsUser = createUserAndGrantScope("reports_usr_", reportsRole, StockOperationType.RECEIPT);
		Context.flushSession();
		Context.logout();
		Context.authenticate(reportsUser.getUsername(), PASSWORD);
		
		assertFalse(Context.hasPrivilege(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES));
		assertEquals(0, stockManagementService.findBatchJobs(new BatchJobSearchFilter()).getData().size());
	}
	
	@Test
	@SuppressWarnings("unchecked")
	public void scheduledJobs_shouldLookUpActiveUsersWithoutUserRoleScopePrivilege() throws Exception {
		Role targetRole = createRole("Expiry Target Role", Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE);
		User targetUser = createUserAndGrantScope("job_target_", targetRole, StockOperationType.RECEIPT);
		Role operatorRole = createRole("Job Operator Role", PrivilegeConstants.GET_ROLES, PrivilegeConstants.MANAGE_ROLES);
		User operator = createUserAndGrantScope("job_operator_", operatorRole, StockOperationType.RECEIPT);
		Context.flushSession();
		Context.logout();
		Context.authenticate(operator.getUsername(), PASSWORD);
		
		assertFalse(Context.hasPrivilege(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES));
		
		Method expiryLookup = StockBatchExpiryJob.class.getDeclaredMethod("getUsersToBeNotified", List.class, Map.class,
		    Map.class, StockManagementService.class);
		expiryLookup.setAccessible(true);
		Map<Integer, List<Integer>> expiryUsers = (Map<Integer, List<Integer>>) expiryLookup.invoke(
		    new StockBatchExpiryJob(), Collections.singletonList(scopedLocation.getId()), new HashMap<>(), new HashMap<>(),
		    stockManagementService);
		assertEquals(Collections.singletonList(targetUser.getUserId()), expiryUsers.get(scopedLocation.getId()));
		assertFalse(Context.hasPrivilege(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES));
		
		StockRuleNotificationUser ruleNotification = new StockRuleNotificationUser();
		ruleNotification.setLocationId(scopedLocation.getId());
		ruleNotification.setAlertRole(targetRole.getRole());
		Method ruleLookup = StockRuleEvaluationJob.class.getDeclaredMethod("getUsersToBeNotified", List.class);
		ruleLookup.setAccessible(true);
		Map<Integer, List<Integer>> ruleUsers = (Map<Integer, List<Integer>>) ruleLookup.invoke(new StockRuleEvaluationJob(),
		    Collections.singletonList(ruleNotification));
		assertEquals(Collections.singletonList(targetUser.getUserId()),
		    ruleUsers.get(ruleNotification.getAlertRoleLocationHashCode()));
		assertFalse(Context.hasPrivilege(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES));
	}
	
	private Role createRole(String baseName, String... privileges) {
		UserService userService = Context.getUserService();
		Role role = new Role(baseName + " " + UUID.randomUUID().toString().substring(0, 6), "Domain role");
		for (String privilegeName : privileges) {
			Privilege privilege = userService.getPrivilege(privilegeName);
			if (privilege == null) {
				privilege = userService.savePrivilege(new Privilege(privilegeName, privilegeName));
			}
			role.addPrivilege(privilege);
		}
		return userService.saveRole(role);
	}
	
	private User createUserAndGrantScope(String prefix, Role role, StockOperationType operationType) {
		Person person = new Person();
		person.addName(new PersonName("Domain", null, "User"));
		person.setGender("F");
		User user = new User(Context.getPersonService().savePerson(person));
		user.setUsername(prefix + UUID.randomUUID().toString().substring(0, 8));
		user.addRole(role);
		user = Context.getUserService().createUser(user, PASSWORD);
		
		UserRoleScope scope = new UserRoleScope();
		scope.setUser(user);
		scope.setRole(role);
		scope.setPermanent(true);
		scope.setEnabled(true);
		UserRoleScopeLocation scopeLoc = new UserRoleScopeLocation();
		scopeLoc.setUserRoleScope(scope);
		scopeLoc.setLocation(scopedLocation);
		scope.setUserRoleScopeLocations(new LinkedHashSet<>(Collections.singletonList(scopeLoc)));
		UserRoleScopeOperationType scopeOp = new UserRoleScopeOperationType();
		scopeOp.setUserRoleScope(scope);
		scopeOp.setStockOperationType(operationType);
		scope.setUserRoleScopeOperationTypes(new LinkedHashSet<>(Collections.singletonList(scopeOp)));
		userRoleScopeService.saveUserRoleScope(scope);
		return user;
	}
}

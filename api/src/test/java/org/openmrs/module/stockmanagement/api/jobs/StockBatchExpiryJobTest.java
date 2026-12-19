/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.jobs;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.openmrs.Location;
import org.openmrs.LocationTag;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.api.LocationService;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.api.context.ContextMockHelper;
import org.openmrs.module.stockmanagement.StockLocationTags;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.StockManagementService;
import org.openmrs.module.stockmanagement.api.dto.PartyDTO;
import org.openmrs.module.stockmanagement.api.dto.PartySearchFilter;
import org.openmrs.module.stockmanagement.api.dto.Result;
import org.openmrs.module.stockmanagement.api.dto.StockBatchDTO;
import org.openmrs.module.stockmanagement.api.dto.StockItemInventory;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class StockBatchExpiryJobTest extends BaseModuleContextSensitiveTest {
	
	private static final int MAIN_STORE_LOCATION_ID = 10;
	
	private static final int WARD_LOCATION_ID = 20;
	
	private ContextMockHelper contextMockHelper;
	
	private UserService userService;
	
	private StockManagementService stockManagementService;
	
	@BeforeEach
	public void setup() {
		Context.getAdministrationService().setGlobalProperty("stockmanagement.enableStockBatchJob", "true");
		
		contextMockHelper = new ContextMockHelper();
		userService = mock(UserService.class);
		stockManagementService = mock(StockManagementService.class);
		LocationService locationService = mock(LocationService.class);
		contextMockHelper.setService(UserService.class, userService);
		contextMockHelper.setService(StockManagementService.class, stockManagementService);
		contextMockHelper.setService(LocationService.class, locationService);
		
		LocationTag mainStoreTag = new LocationTag();
		mainStoreTag.setName(StockLocationTags.MAIN_STORE_LOCATION_TAG);
		Location mainStore = new Location();
		mainStore.setLocationId(MAIN_STORE_LOCATION_ID);
		when(locationService.getLocationTagByName(StockLocationTags.MAIN_STORE_LOCATION_TAG)).thenReturn(mainStoreTag);
		when(locationService.getLocationsHavingAnyTag(Collections.singletonList(mainStoreTag)))
		        .thenReturn(Collections.singletonList(mainStore));
		
		PartyDTO mainStoreParty = new PartyDTO();
		mainStoreParty.setId(100);
		mainStoreParty.setLocationId(MAIN_STORE_LOCATION_ID);
		PartyDTO wardParty = new PartyDTO();
		wardParty.setId(200);
		wardParty.setLocationId(WARD_LOCATION_ID);
		List<PartyDTO> stockHoldingParties = Arrays.asList(mainStoreParty, wardParty);
		when(stockManagementService.getAllStockHoldingPartyList()).thenReturn(stockHoldingParties);
		lenient().when(stockManagementService.findParty(any(PartySearchFilter.class)))
		        .thenReturn(new Result<>(stockHoldingParties, stockHoldingParties.size()));
		
		StockBatchDTO batch = new StockBatchDTO();
		batch.setId(1);
		when(stockManagementService.getExpiringStockBatchesDueForNotification(anyInt()))
		        .thenReturn(Collections.singletonList(batch));
		when(stockManagementService.getStockBatchLocationInventory(Collections.singletonList(batch.getId())))
		        .thenReturn(Arrays.asList(inventoryAt(mainStoreParty, batch), inventoryAt(wardParty, batch)));
		lenient().when(stockManagementService.getActiveUsersAssignedForScope(anyInt(), anyList()))
		        .thenReturn(Collections.emptyList());
	}
	
	@AfterEach
	public void teardown() {
		contextMockHelper.revertMocks();
	}
	
	@Test
	public void executeInternal_shouldSelectPrivilegedCustomRoleEvenWhenLegacyRolesExist() {
		Role manager = new Role("Inventory Manager");
		Role clerk = new Role("Inventory Clerk");
		Role customRole = roleWithMutationPrivilege("Stock Supervisor");
		Role unrelatedRole = new Role("Unrelated Role");
		setAvailableRoles(manager, clerk, customRole, unrelatedRole);
		
		new StockBatchExpiryJob().executeInternal();
		
		assertScopedRoleLookups("Stock Supervisor");
	}
	
	@Test
	public void executeInternal_shouldIncludePrivilegedLegacyRolesAndChildRolesWithoutDuplicates() {
		Role manager = roleWithMutationPrivilege("Inventory Manager");
		Role clerk = roleWithMutationPrivilege("Inventory Clerk");
		Role customRole = roleWithMutationPrivilege("Stock Supervisor");
		Role child = new Role("Stock Supervisor Child");
		Role retiredChild = new Role("Retired Stock Supervisor Child");
		retiredChild.setRetired(true);
		manager.setChildRoles(Collections.singleton(child));
		customRole.setChildRoles(new HashSet<>(Arrays.asList(child, retiredChild)));
		child.setInheritedRoles(new HashSet<>(Arrays.asList(manager, customRole)));
		retiredChild.setInheritedRoles(Collections.singleton(customRole));
		setAvailableRoles(manager, clerk, customRole, child, retiredChild);
		
		new StockBatchExpiryJob().executeInternal();
		
		assertScopedRoleLookups("Inventory Manager", "Inventory Clerk", "Stock Supervisor", "Stock Supervisor Child");
	}
	
	@Test
	public void executeInternal_shouldSkipScopedUserLookupsWhenNoRolesHaveMutationPrivilege() {
		setAvailableRoles(new Role("Inventory Manager"), new Role("Inventory Clerk"), new Role("Unrelated Role"));
		
		new StockBatchExpiryJob().executeInternal();
		
		verify(stockManagementService, never()).getActiveUsersAssignedForScope(anyInt(), anyList());
	}
	
	@Test
	public void executeInternal_shouldSelectPrivilegedRoleWhenNoLegacyRoleExists() {
		setAvailableRoles(roleWithMutationPrivilege("Stock Supervisor"), new Role("Unrelated Role"));
		
		new StockBatchExpiryJob().executeInternal();
		
		assertScopedRoleLookups("Stock Supervisor");
	}
	
	private void setAvailableRoles(Role... roles) {
		when(userService.getAllRoles()).thenReturn(Arrays.asList(roles));
		for (Role role : roles) {
			lenient().when(userService.getRole(role.getRole())).thenReturn(role);
		}
	}
	
	private Role roleWithMutationPrivilege(String name) {
		Role role = new Role(name);
		role.addPrivilege(new Privilege(Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE));
		return role;
	}
	
	private StockItemInventory inventoryAt(PartyDTO party, StockBatchDTO batch) {
		StockItemInventory inventory = new StockItemInventory();
		inventory.setPartyId(party.getId());
		inventory.setStockBatchId(batch.getId());
		inventory.setQuantity(BigDecimal.ONE);
		return inventory;
	}
	
	@SuppressWarnings("unchecked")
	private void assertScopedRoleLookups(String... expectedRoles) {
		ArgumentCaptor<List<String>> roles = ArgumentCaptor.forClass(List.class);
		verify(stockManagementService).getActiveUsersAssignedForScope(eq(MAIN_STORE_LOCATION_ID), roles.capture());
		assertThat(roles.getValue(), containsInAnyOrder(expectedRoles));
		verify(stockManagementService).getActiveUsersAssignedForScope(eq(WARD_LOCATION_ID), roles.capture());
		assertThat(roles.getValue(), containsInAnyOrder(expectedRoles));
		verify(stockManagementService, times(2)).getActiveUsersAssignedForScope(anyInt(), anyList());
	}
}

/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement;

import org.apache.commons.lang.StringUtils;
import org.apache.commons.lang.time.DateUtils;
import org.hibernate.Query;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.openmrs.Concept;
import org.openmrs.Drug;
import org.openmrs.Location;
import org.openmrs.Order;
import org.openmrs.Patient;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.APIException;
import org.openmrs.api.LocationService;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.api.db.hibernate.DbSession;
import org.openmrs.api.db.hibernate.DbSessionFactory;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.dao.StockManagementDao;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.StockManagementException;
import org.openmrs.module.stockmanagement.api.dto.BatchJobDTO;
import org.openmrs.module.stockmanagement.api.dto.BatchJobSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.DispenseRequest;
import org.openmrs.module.stockmanagement.api.dto.ImportResult;
import org.openmrs.module.stockmanagement.api.dto.OrderItemDTO;
import org.openmrs.module.stockmanagement.api.dto.OrderItemSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.PartyDTO;
import org.openmrs.module.stockmanagement.api.dto.PartySearchFilter;
import org.openmrs.module.stockmanagement.api.dto.PrivilegeScope;
import org.openmrs.module.stockmanagement.api.dto.RecordPrivilegeFilter;
import org.openmrs.module.stockmanagement.api.dto.Result;
import org.openmrs.module.stockmanagement.api.dto.StockBatchDTO;
import org.openmrs.module.stockmanagement.api.dto.StockBatchSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.StockInventoryResult;
import org.openmrs.module.stockmanagement.api.dto.StockItemDTO;
import org.openmrs.module.stockmanagement.api.dto.StockItemInventory;
import org.openmrs.module.stockmanagement.api.dto.StockItemInventorySearchFilter;
import org.openmrs.module.stockmanagement.api.dto.StockItemPackagingUOMDTO;
import org.openmrs.module.stockmanagement.api.dto.StockItemPackagingUOMSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.StockItemSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.StockItemTransactionDTO;
import org.openmrs.module.stockmanagement.api.dto.StockItemTransactionSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.StockOperationDTO;
import org.openmrs.module.stockmanagement.api.dto.StockOperationItemCost;
import org.openmrs.module.stockmanagement.api.dto.StockOperationItemDTO;
import org.openmrs.module.stockmanagement.api.dto.StockOperationItemSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.StockOperationLinkDTO;
import org.openmrs.module.stockmanagement.api.dto.StockOperationSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.StockRuleDTO;
import org.openmrs.module.stockmanagement.api.dto.StockRuleSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeDTO;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeLocationDTO;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeLocationSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeOperationTypeSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.UserRoleScopeSearchFilter;
import org.openmrs.module.stockmanagement.api.dto.reporting.StockOperationLineItem;
import org.openmrs.module.stockmanagement.api.dto.reporting.StockOperationLineItemFilter;
import org.openmrs.module.stockmanagement.api.impl.StockManagementServiceImpl;
import org.openmrs.module.stockmanagement.api.jobs.StockItemImportJob;
import org.openmrs.module.stockmanagement.api.model.BatchJob;
import org.openmrs.module.stockmanagement.api.model.BatchJobStatus;
import org.openmrs.module.stockmanagement.api.model.BatchJobType;
import org.openmrs.module.stockmanagement.api.model.OrderItem;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockBatch;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUomReference;
import org.openmrs.module.stockmanagement.api.model.StockItemTransaction;
import org.openmrs.module.stockmanagement.api.model.StockOperation;
import org.openmrs.module.stockmanagement.api.model.StockOperationItem;
import org.openmrs.module.stockmanagement.api.model.StockOperationStatus;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.StockRule;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.test.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThat;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.openmrs.util.OpenmrsUtil;
import org.apache.commons.lang3.time.DateFormatUtils;

/**
 * This is a unit test, which verifies logic in StockManagementService. It doesn't extend
 * BaseModuleContextSensitiveTest, thus it is run without the in-memory DB and Spring context.
 */
public class StockManagementServiceTest extends BaseModuleContextSensitiveTest {
	
	@InjectMocks
	StockManagementServiceImpl stockManagementService;
	
	@Autowired
	DbSessionFactory sessionFactory;
	
	@Autowired
	private StockSourceDAO stockSourceDAO;
	
	private StockManagementDao daoInstance;
	
	private static EntityUtil entityUtil;
	
	private StockManagementDao dao() {
		if (daoInstance == null) {
			daoInstance = new StockManagementDao();
			daoInstance.setSessionFactory(sessionFactory);
		}
		return daoInstance;
	}
	
	@Before
	public void setup() throws Exception {
		initializeInMemoryDatabase();
		executeDataSet(EntityUtil.STOCK_MANAGEMENT_DATA_SET);
	}
	
	private EntityUtil eu() {
		if (entityUtil == null) {
			Drug drug = Context.getConceptService().getDrug(3);
			Concept concept = drug.getConcept();
			Role role = Context.getUserService().getRole("Provider");
			Patient patient = Context.getPatientService().getPatient(2);
			User user = Context.getUserService().getUser(501);
			Location location = Context.getLocationService().getLocation(1);
			entityUtil = new EntityUtil(drug, user, location, role, concept, patient);
		}
		return entityUtil;
	}
	
	//	@Mock
	//	StockManagementDao dao;
	//
	//	@Mock
	//	UserService userService;
	
	@Before
	public void setupMocks() {
		MockitoAnnotations.initMocks(this);
		stockManagementService.setStockSourceDAO(stockSourceDAO);
	}
	
	@Test
	public void findUserRoleScopes_shouldFilterOnAllCriteria() {
		stockManagementService.setDao(dao());
		UserRoleScope userRoleScope = eu().newUserRoleScope(dao());
		userRoleScope.setVoided(false);
		dao().saveUserRoleScope(userRoleScope);
		
		UserRoleScopeLocation userRoleScopeLocation = eu().newUserRoleScopeLocation(dao());
		UserRoleScope userRoleScope2 = userRoleScopeLocation.getUserRoleScope();
		userRoleScope2.setVoided(false);
		dao().saveUserRoleScope(userRoleScope2);
		userRoleScopeLocation.setVoided(false);
		dao().saveUserRoleScopeLocation(userRoleScopeLocation);
		
		UserRoleScopeOperationType userRoleScopeOperationType = eu().newUserRoleScopeOperationType(dao());
		UserRoleScope userRoleScope3 = userRoleScopeOperationType.getUserRoleScope();
		userRoleScope3.setVoided(false);
		dao().saveUserRoleScope(userRoleScope3);
		userRoleScopeOperationType.setVoided(false);
		dao().saveUserRoleScopeOperationType(userRoleScopeOperationType);
		userRoleScopeOperationType = dao().getUserRoleScopeOperationTypeByUuid(userRoleScopeOperationType.getUuid());
		
		//Let's clean up the cache to be sure getUserRoleScopeByUuid fetches from DB and not from cache
		Context.flushSession();
		Context.flushSession();
		
		UserRoleScopeSearchFilter filter = new UserRoleScopeSearchFilter();
		filter.setLimit(10);
		filter.setStartIndex(0);
		Result<UserRoleScopeDTO> result = stockManagementService.findUserRoleScopes(filter);
		assertThat(result.getData().size(), greaterThanOrEqualTo(3));
		assertTrue(
		    result.getData().stream().filter(p -> p.getUuid().equals(userRoleScope.getUuid())).findFirst().isPresent());
		assertTrue(
		    result.getData().stream().filter(p -> p.getUuid().equals(userRoleScopeLocation.getUserRoleScope().getUuid()))
		            .findFirst().isPresent());
		final UserRoleScopeOperationType finalUserRoleScopeOperationType = userRoleScopeOperationType;
		assertTrue(result.getData().stream()
		        .filter(p -> p.getUuid().equals(finalUserRoleScopeOperationType.getUserRoleScope().getUuid())).findFirst()
		        .isPresent());
		
		assertEquals(result.getData().stream().filter(p -> p.getUuid().equals(userRoleScope.getUuid())).findFirst().get()
		        .getUserFamilyName(),
		    userRoleScope.getUser().getFamilyName());
		assertEquals(
		    result.getData().stream().filter(p -> p.getUuid().equals(userRoleScopeLocation.getUserRoleScope().getUuid()))
		            .findFirst().get().getLocations().get(0).getLocationName(),
		    userRoleScopeLocation.getLocation().getName());
		assertEquals(
		    result.getData().stream()
		            .filter(p -> p.getUuid().equals(finalUserRoleScopeOperationType.getUserRoleScope().getUuid()))
		            .findFirst().get().getOperationTypes().get(0).getOperationTypeName(),
		    userRoleScopeOperationType.getStockOperationType().getName());
		
		filter = new UserRoleScopeSearchFilter();
		filter.setLocation(userRoleScopeLocation.getLocation());
		result = stockManagementService.findUserRoleScopes(filter);
		assertFalse(
		    result.getData().stream().filter(p -> p.getUuid().equals(userRoleScope.getUuid())).findFirst().isPresent());
		assertTrue(
		    result.getData().stream().filter(p -> p.getUuid().equals(userRoleScopeLocation.getUserRoleScope().getUuid()))
		            .findFirst().isPresent());
		assertFalse(result.getData().stream()
		        .filter(p -> p.getUuid().equals(finalUserRoleScopeOperationType.getUserRoleScope().getUuid())).findFirst()
		        .isPresent());
		
		filter = new UserRoleScopeSearchFilter();
		filter.setOperationType(userRoleScopeOperationType.getStockOperationType());
		result = stockManagementService.findUserRoleScopes(filter);
		assertFalse(
		    result.getData().stream().filter(p -> p.getUuid().equals(userRoleScope.getUuid())).findFirst().isPresent());
		assertFalse(
		    result.getData().stream().filter(p -> p.getUuid().equals(userRoleScopeLocation.getUserRoleScope().getUuid()))
		            .findFirst().isPresent());
		assertTrue(result.getData().stream()
		        .filter(p -> p.getUuid().equals(finalUserRoleScopeOperationType.getUserRoleScope().getUuid())).findFirst()
		        .isPresent());
		
		filter = new UserRoleScopeSearchFilter();
		filter.setName(userRoleScope.getUser().getFamilyName());
		result = stockManagementService.findUserRoleScopes(filter);
		assertTrue(
		    result.getData().stream().filter(p -> p.getUuid().equals(userRoleScope.getUuid())).findFirst().isPresent());
		assertTrue(
		    result.getData().stream().filter(p -> p.getUuid().equals(userRoleScopeLocation.getUserRoleScope().getUuid()))
		            .findFirst().isPresent());
		assertTrue(result.getData().stream()
		        .filter(p -> p.getUuid().equals(finalUserRoleScopeOperationType.getUserRoleScope().getUuid())).findFirst()
		        .isPresent());
		
		filter = new UserRoleScopeSearchFilter();
		filter.setName(UUID.randomUUID().toString());
		result = stockManagementService.findUserRoleScopes(filter);
		assertFalse(
		    result.getData().stream().filter(p -> p.getUuid().equals(userRoleScope.getUuid())).findFirst().isPresent());
		assertFalse(
		    result.getData().stream().filter(p -> p.getUuid().equals(userRoleScopeLocation.getUserRoleScope().getUuid()))
		            .findFirst().isPresent());
		assertFalse(result.getData().stream()
		        .filter(p -> p.getUuid().equals(finalUserRoleScopeOperationType.getUserRoleScope().getUuid())).findFirst()
		        .isPresent());
	}
	
	@Test
	public void findStockOperations_shouldFilterOnAllCriteria() {
		stockManagementService.setDao(dao());
		StockOperation so = eu().newStockOperation(dao());
		so.setVoided(false);
		so.setOperationNumber(so.getOperationNumber().toUpperCase());
		daoInstance.saveStockOperation(so);
		StockOperationSearchFilter filter = new StockOperationSearchFilter();
		filter.setLimit(10);
		filter.setStartIndex(0);
		Result<StockOperationDTO> result = dao().findStockOperations(filter, null);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		
		filter = new StockOperationSearchFilter();
		filter.setLocationId(so.getSource().getLocation().getLocationId());
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setLocationId(so.getDestination().getLocation().getLocationId());
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setLocationId(so.getAtLocation().getLocationId());
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setOperationDateMax(so.getOperationDate());
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setOperationDateMax(DateUtils.addDays(so.getOperationDate(), 1));
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setOperationDateMax(DateUtils.addDays(so.getOperationDate(), -1));
		result = dao().findStockOperations(filter, null);
		assertFalse(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setOperationDateMin(so.getOperationDate());
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setOperationDateMin(DateUtils.addDays(so.getOperationDate(), 1));
		result = dao().findStockOperations(filter, null);
		assertFalse(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setOperationDateMin(DateUtils.addDays(so.getOperationDate(), -1));
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setOperationNumber(so.getOperationNumber());
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setOperationTypes(Arrays.asList(so.getStockOperationType()));
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setOperationTypes(Arrays.asList(StockOperationType.STOCKTAKE));
		result = stockManagementService.findStockOperations(filter);
		assertFalse(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setStatus(Arrays.asList(so.getStatus()));
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setStatus(Arrays.asList(
		    Arrays.asList(StockOperationStatus.values()).stream().filter(p -> p != so.getStatus()).findFirst().get()));
		result = dao().findStockOperations(filter, null);
		assertFalse(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setStockItemId(Integer.MAX_VALUE - 10);
		result = dao().findStockOperations(filter, null);
		assertFalse(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setStockOperationUuid(so.getUuid());
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setStockOperationUuid(so.getUuid() + "00");
		result = dao().findStockOperations(filter, null);
		assertFalse(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setPartyId(so.getSource().getId());
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setPartyId(so.getDestination().getId());
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setSourceTypeIds(Arrays.asList(Integer.MAX_VALUE));
		result = dao().findStockOperations(filter, null);
		assertFalse(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		String searchText = null;
		if (so.getDestination().getLocation() != null) {
			searchText = so.getDestination().getLocation().getName().substring(0,
			    Math.min(3, so.getDestination().getLocation().getName().length()));
		} else if (so.getDestination().getStockSource() != null) {
			searchText = so.getDestination().getStockSource().getName().substring(0,
			    Math.min(3, so.getDestination().getStockSource().getName().length()));
		}
		filter.setSearchText(searchText);
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		searchText = null;
		if (so.getSource().getLocation() != null) {
			searchText = so.getDestination().getLocation().getName().substring(0,
			    Math.min(3, so.getSource().getLocation().getName().length()));
		} else if (so.getSource().getStockSource() != null) {
			searchText = so.getDestination().getStockSource().getName().substring(0,
			    Math.min(3, so.getSource().getStockSource().getName().length()));
		}
		filter.setSearchText(searchText);
		result = dao().findStockOperations(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		searchText = null;
		if (so.getSource().getLocation() != null) {
			searchText = so.getDestination().getLocation().getName().substring(0,
			    Math.min(3, so.getSource().getLocation().getName().length()));
		} else if (so.getSource().getStockSource() != null) {
			searchText = so.getDestination().getStockSource().getName().substring(0,
			    Math.min(3, so.getSource().getStockSource().getName().length()));
		}
		filter.setSearchText(searchText + "b_540");
		result = dao().findStockOperations(filter, null);
		assertFalse(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationSearchFilter();
		filter.setLocationId(so.getSource().getLocation().getLocationId());
		HashSet<RecordPrivilegeFilter> recordPrivilegeFilters = new HashSet<>();
		RecordPrivilegeFilter recordPrivilegeFilter = new RecordPrivilegeFilter();
		recordPrivilegeFilter.setOperationType(StockOperationType.STOCKTAKE);
		recordPrivilegeFilter.setLocationId(so.getDestination().getLocation().getId());
		recordPrivilegeFilters.add(recordPrivilegeFilter);
		result = dao().findStockOperations(filter, recordPrivilegeFilters);
		assertFalse(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
	}
	
	@Test
	public void getAllDTOS_shouldHaveAllLocations() {
		stockManagementService.setDao(dao());
		List<PartyDTO> partyDTOs = stockManagementService.getAllParties();
	}
	
	@Test
	public void getFlattenedUserRoleScopesByUser_shouldHaveAllLocations() {
		stockManagementService.setDao(dao());
		dao().getFlattenedUserRoleScopesByUser(eu().getUser(), new HashSet<Role>(Arrays.asList(eu().getRole())), null, null);
	}
	
	@Test
	public void getFlattenedUserRoleScopesByUser_shouldOnlyReturnScopesForTheGivenOperationType() {
		eu().getParty(dao());
		UserRoleScope userRoleScope = eu().newUserRoleScope(dao());
		userRoleScope.setVoided(false);
		userRoleScope.setEnabled(true);
		userRoleScope.setPermanent(true);
		dao().saveUserRoleScope(userRoleScope);
		UserRoleScopeLocation scopeLocation = eu().newUserRoleScopeLocation(dao());
		scopeLocation.setUserRoleScope(userRoleScope);
		scopeLocation.setVoided(false);
		scopeLocation.setEnableDescendants(false);
		dao().saveUserRoleScopeLocation(scopeLocation);
		UserRoleScopeOperationType scopeOperationType = eu().newUserRoleScopeOperationType(dao());
		scopeOperationType.setUserRoleScope(userRoleScope);
		scopeOperationType.setVoided(false);
		scopeOperationType.setStockOperationType(StockOperationType.ADJUSTMENT);
		dao().saveUserRoleScopeOperationType(scopeOperationType);
		Context.flushSession();
		Set<Role> roles = Collections.singleton(eu().getRole());
		
		List<PrivilegeScope> adjustmentScopes = dao().getFlattenedUserRoleScopesByUser(eu().getUser(), roles,
		    eu().getLocation(), StockOperationType.ADJUSTMENT);
		List<PrivilegeScope> receiptScopes = dao().getFlattenedUserRoleScopesByUser(eu().getUser(), roles,
		    eu().getLocation(), StockOperationType.RECEIPT);
		
		assertFalse(adjustmentScopes.isEmpty());
		assertTrue(adjustmentScopes.stream().allMatch(p -> p.getStockOperationType() == StockOperationType.ADJUSTMENT));
		assertTrue(receiptScopes.isEmpty());
	}
	
	@Test
	public void findStockItemPackagingUOMs_shouldFilterOnAllCriteria() {
		stockManagementService.setDao(dao());
		StockItemPackagingUOM so = eu().newStockItemPackagingUOM(dao());
		so.setVoided(false);
		daoInstance.saveStockItemPackagingUOM(so);
		StockItemPackagingUOMSearchFilter filter = new StockItemPackagingUOMSearchFilter();
		filter.setLimit(10);
		filter.setStartIndex(0);
		Result<StockItemPackagingUOMDTO> result = stockManagementService.findStockItemPackagingUOMs(filter);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		
		filter = new StockItemPackagingUOMSearchFilter();
		filter.setStockItemUuids(Arrays.asList(so.getStockItem().getUuid()));
		result = stockManagementService.findStockItemPackagingUOMs(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockItemPackagingUOMSearchFilter();
		filter.setStockItemIds(Arrays.asList(so.getStockItem().getId()));
		result = stockManagementService.findStockItemPackagingUOMs(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
	}
	
	@Test
	public void findStockOperationItems_shouldFilterOnAllCriteria() {
		stockManagementService.setDao(dao());
		StockOperationItem so = eu().newStockOperationItem(dao());
		so.setVoided(false);
		daoInstance.saveStockOperationItem(so);
		StockOperationItemSearchFilter filter = new StockOperationItemSearchFilter();
		filter.setIncludePackagingUnitName(true);
		filter.setIncludeStockUnitName(true);
		filter.setLimit(10);
		filter.setStartIndex(0);
		Result<StockOperationItemDTO> result = stockManagementService.findStockOperationItems(filter);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		
		filter = new StockOperationItemSearchFilter();
		filter.setIncludePackagingUnitName(true);
		filter.setIncludeStockUnitName(true);
		filter.setStockItemUuid(so.getStockItem().getUuid());
		result = stockManagementService.findStockOperationItems(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationItemSearchFilter();
		filter.setIncludePackagingUnitName(true);
		filter.setIncludeStockUnitName(true);
		filter.setStockOperationUuids(Arrays.asList(so.getStockOperation().getUuid()));
		result = stockManagementService.findStockOperationItems(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationItemSearchFilter();
		filter.setIncludePackagingUnitName(true);
		filter.setIncludeStockUnitName(true);
		filter.setStockOperationIds(Arrays.asList(so.getStockOperation().getId()));
		result = stockManagementService.findStockOperationItems(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
	}
	
	@Test
	public void findStockOperationItemCosts_shouldFilterOnAllCriteria() {
		stockManagementService.setDao(dao());
		StockOperationItem so = eu().newStockOperationItem(dao());
		so.setVoided(false);
		daoInstance.saveStockOperationItem(so);
		StockOperationItemSearchFilter filter = new StockOperationItemSearchFilter();
		filter.setIncludePackagingUnitName(true);
		filter.setIncludeStockUnitName(true);
		filter.setLimit(10);
		filter.setStartIndex(0);
		Result<StockOperationItemCost> result = stockManagementService.getStockOperationItemCosts(filter);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		
		filter = new StockOperationItemSearchFilter();
		filter.setIncludePackagingUnitName(true);
		filter.setIncludeStockUnitName(true);
		filter.setStockItemUuid(so.getStockItem().getUuid());
		result = stockManagementService.getStockOperationItemCosts(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationItemSearchFilter();
		filter.setIncludePackagingUnitName(true);
		filter.setIncludeStockUnitName(true);
		filter.setStockOperationUuids(Arrays.asList(so.getStockOperation().getUuid()));
		result = stockManagementService.getStockOperationItemCosts(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockOperationItemSearchFilter();
		filter.setIncludePackagingUnitName(true);
		filter.setIncludeStockUnitName(true);
		filter.setStockOperationIds(Arrays.asList(so.getStockOperation().getId()));
		result = stockManagementService.getStockOperationItemCosts(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
	}
	
	@Test
	public void findStockBatchs_shouldFilterOnAllCriteria() {
		stockManagementService.setDao(dao());
		StockBatch so = eu().newStockBatch(dao());
		so.setVoided(false);
		daoInstance.saveStockBatch(so);
		
		StockBatchSearchFilter filter = new StockBatchSearchFilter();
		filter.setLimit(10);
		filter.setStartIndex(0);
		Result<StockBatchDTO> result = stockManagementService.findStockBatches(filter);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		
		filter = new StockBatchSearchFilter();
		filter.setStockItemUuid(so.getStockItem().getUuid());
		result = stockManagementService.findStockBatches(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockBatchSearchFilter();
		filter.setStockItemId(so.getStockItem().getId());
		result = stockManagementService.findStockBatches(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
	}
	
	@Test
	public void findStockItems_shouldFilterOnAllCriteria() {
		stockManagementService.setDao(dao());
		StockItem so = eu().newStockItem(dao(), true);
		so.setVoided(false);
		daoInstance.saveStockItem(so);
		
		StockItemSearchFilter filter = new StockItemSearchFilter();
		filter.setLimit(10);
		filter.setStartIndex(0);
		Result<StockItemDTO> result = stockManagementService.findStockItems(filter);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		
		filter = new StockItemSearchFilter();
		filter.setDrugs(Arrays.asList(so.getDrug()));
		result = stockManagementService.findStockItems(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockItemSearchFilter();
		filter.setConcepts(Arrays.asList(so.getConcept()));
		result = stockManagementService.findStockItems(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockItemSearchFilter();
		filter.setSearchEitherDrugsOrConcepts(true);
		filter.setConcepts(Arrays.asList(so.getConcept()));
		filter.setDrugs(Arrays.asList(so.getDrug()));
		result = stockManagementService.findStockItems(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
		
		filter = new StockItemSearchFilter();
		filter.setUuid(so.getUuid());
		result = stockManagementService.findStockItems(filter);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(so.getUuid())));
	}
	
	@Test
	public void findStockItems_shouldTreatStartIndexAsRowOffset() {
		stockManagementService.setDao(dao());
		for (int i = 0; i < 5; i++) {
			StockItem stockItem = eu().newStockItem(dao(), true);
			stockItem.setVoided(false);
			dao().saveStockItem(stockItem);
		}
		
		List<String> allUuids = stockManagementService.findStockItems(new StockItemSearchFilter()).getData().stream()
		        .map(StockItemDTO::getUuid).collect(Collectors.toList());
		assertThat(allUuids.size(), greaterThanOrEqualTo(5));
		
		StockItemSearchFilter filter = new StockItemSearchFilter();
		filter.setLimit(2);
		filter.setStartIndex(2);
		Result<StockItemDTO> secondPage = stockManagementService.findStockItems(filter);
		assertEquals(allUuids.subList(2, 4),
		    secondPage.getData().stream().map(StockItemDTO::getUuid).collect(Collectors.toList()));
		
		filter.setStartIndex(1);
		Result<StockItemDTO> unalignedPage = stockManagementService.findStockItems(filter);
		assertEquals(allUuids.subList(1, 3),
		    unalignedPage.getData().stream().map(StockItemDTO::getUuid).collect(Collectors.toList()));
	}
	
	@Test
	public void findStockItems_shouldReturnEveryRowOnceWhenWalkingPagesByRowOffset() {
		stockManagementService.setDao(dao());
		for (int i = 0; i < 5; i++) {
			StockItem stockItem = eu().newStockItem(dao(), true);
			stockItem.setVoided(false);
			dao().saveStockItem(stockItem);
		}
		
		List<String> allUuids = stockManagementService.findStockItems(new StockItemSearchFilter()).getData().stream()
		        .map(StockItemDTO::getUuid).collect(Collectors.toList());
		
		int limit = 2;
		int startIndex = 0;
		List<String> walkedUuids = new ArrayList<>();
		Result<StockItemDTO> page;
		do {
			StockItemSearchFilter filter = new StockItemSearchFilter();
			filter.setLimit(limit);
			filter.setStartIndex(startIndex);
			page = stockManagementService.findStockItems(filter);
			assertEquals((long) allUuids.size(), (long) page.getTotalRecordCount());
			page.getData().forEach(p -> walkedUuids.add(p.getUuid()));
			// The REST next link points at startIndex + limit
			startIndex += limit;
		} while (page.hasMoreResults());
		
		assertEquals(allUuids, walkedUuids);
	}
	
	/**
	 * Checks that a search reads startIndex as a row offset: an unaligned offset of 1 with a limit of 2
	 * must return the second and third rows of the unpaged result.
	 */
	private <T> void assertStartIndexIsRowOffset(BiFunction<Integer, Integer, Result<T>> search, Function<T, Object> key) {
		List<Object> allKeys = search.apply(null, null).getData().stream().map(key).collect(Collectors.toList());
		assertThat(allKeys.size(), greaterThanOrEqualTo(3));
		
		Result<T> page = search.apply(1, 2);
		assertEquals(allKeys.subList(1, 3), page.getData().stream().map(key).collect(Collectors.toList()));
		assertEquals((long) allKeys.size(), (long) page.getTotalRecordCount());
	}
	
	@Test
	public void findStockItemEntities_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			StockItem stockItem = eu().newStockItem(dao(), false);
			stockItem.setVoided(false);
			dao().saveStockItem(stockItem);
		}
		assertStartIndexIsRowOffset((startIndex, limit) -> {
			StockItemSearchFilter filter = new StockItemSearchFilter();
			filter.setStartIndex(startIndex);
			filter.setLimit(limit);
			return dao().findStockItemEntities(filter);
		}, StockItem::getUuid);
	}
	
	@Test
	public void findStockOperations_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			StockOperation stockOperation = eu().newStockOperation(dao());
			stockOperation.setVoided(false);
			dao().saveStockOperation(stockOperation);
		}
		assertStartIndexIsRowOffset((startIndex, limit) -> {
			StockOperationSearchFilter filter = new StockOperationSearchFilter();
			filter.setStartIndex(startIndex);
			filter.setLimit(limit);
			return dao().findStockOperations(filter, null);
		}, StockOperationDTO::getUuid);
	}
	
	@Test
	public void findParty_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			Party party = eu().newParty(dao());
			party.setVoided(false);
			dao().saveParty(party);
		}
		assertStartIndexIsRowOffset((startIndex, limit) -> {
			PartySearchFilter filter = new PartySearchFilter();
			filter.setStartIndex(startIndex);
			filter.setLimit(limit);
			return dao().findParty(filter);
		}, PartyDTO::getUuid);
	}
	
	@Test
	public void findStockItemPackagingUOMs_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao());
			packagingUom.setVoided(false);
			dao().saveStockItemPackagingUOM(packagingUom);
		}
		assertStartIndexIsRowOffset((startIndex, limit) -> {
			StockItemPackagingUOMSearchFilter filter = new StockItemPackagingUOMSearchFilter();
			filter.setStartIndex(startIndex);
			filter.setLimit(limit);
			return dao().findStockItemPackagingUOMs(filter);
		}, StockItemPackagingUOMDTO::getUuid);
	}
	
	@Test
	public void findStockOperationItems_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			StockOperationItem stockOperationItem = eu().newStockOperationItem(dao());
			stockOperationItem.setVoided(false);
			dao().saveStockOperationItem(stockOperationItem);
		}
		assertStartIndexIsRowOffset((startIndex, limit) -> {
			StockOperationItemSearchFilter filter = new StockOperationItemSearchFilter();
			filter.setStartIndex(startIndex);
			filter.setLimit(limit);
			return dao().findStockOperationItems(filter);
		}, StockOperationItemDTO::getUuid);
	}
	
	@Test
	public void findStockBatches_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			StockBatch stockBatch = eu().newStockBatch(dao());
			stockBatch.setVoided(false);
			dao().saveStockBatch(stockBatch);
		}
		assertStartIndexIsRowOffset((startIndex, limit) -> {
			StockBatchSearchFilter filter = new StockBatchSearchFilter();
			filter.setStartIndex(startIndex);
			filter.setLimit(limit);
			return dao().findStockBatches(filter);
		}, StockBatchDTO::getUuid);
	}
	
	@Test
	public void findStockItemTransactions_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			dao().saveStockItemTransaction(eu().newStockItemTransaction(dao()));
		}
		assertStartIndexIsRowOffset((startIndex, limit) -> {
			StockItemTransactionSearchFilter filter = new StockItemTransactionSearchFilter();
			filter.setStartIndex(startIndex);
			filter.setLimit(limit);
			return dao().findStockItemTransactions(filter, null);
		}, StockItemTransactionDTO::getUuid);
	}
	
	@Test
	public void findOrderItems_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			StockItem stockItem = eu().newStockItem(dao(), false);
			dao().saveStockItem(stockItem);
			StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
			dao().saveStockItemPackagingUOM(packagingUom);
			OrderItem orderItem = eu().newOrderItem(dao(), stockItem, packagingUom);
			orderItem.setVoided(false);
			dao().saveOrderItem(orderItem);
		}
		assertStartIndexIsRowOffset((startIndex, limit) -> {
			OrderItemSearchFilter filter = new OrderItemSearchFilter();
			filter.setStartIndex(startIndex);
			filter.setLimit(limit);
			return dao().findOrderItems(filter, null);
		}, OrderItemDTO::getUuid);
	}
	
	@Test
	public void findStockRules_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			StockRule stockRule = eu().newStockRule(dao());
			stockRule.setVoided(false);
			dao().saveStockRule(stockRule);
		}
		assertStartIndexIsRowOffset((startIndex, limit) -> {
			StockRuleSearchFilter filter = new StockRuleSearchFilter();
			filter.setStartIndex(startIndex);
			filter.setLimit(limit);
			return dao().findStockRules(filter, null);
		}, StockRuleDTO::getUuid);
	}
	
	@Test
	public void findBatchJobs_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			BatchJob batchJob = eu().newBatchJob(dao());
			batchJob.setVoided(false);
			dao().saveBatchJob(batchJob);
		}
		assertStartIndexIsRowOffset((startIndex, limit) -> {
			BatchJobSearchFilter filter = new BatchJobSearchFilter();
			filter.setStartIndex(startIndex);
			filter.setLimit(limit);
			return dao().findBatchJobs(filter, null);
		}, BatchJobDTO::getUuid);
	}
	
	@Test
	public void findUserRoleScopeLocations_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			UserRoleScopeLocation userRoleScopeLocation = eu().newUserRoleScopeLocation(dao());
			userRoleScopeLocation.setVoided(false);
			dao().saveUserRoleScopeLocation(userRoleScopeLocation);
		}
		assertStartIndexIsRowOffset((startIndex, limit) -> {
			UserRoleScopeLocationSearchFilter filter = new UserRoleScopeLocationSearchFilter();
			filter.setStartIndex(startIndex);
			filter.setLimit(limit);
			return dao().findUserRoleScopeLocations(filter);
		}, UserRoleScopeLocation::getUuid);
	}
	
	@Test
	public void findUserRoleScopeOperationTypeFilters_shouldTreatStartIndexAsRowOffset() {
		for (int i = 0; i < 3; i++) {
			UserRoleScopeOperationType userRoleScopeOperationType = eu().newUserRoleScopeOperationType(dao());
			userRoleScopeOperationType.setVoided(false);
			dao().saveUserRoleScopeOperationType(userRoleScopeOperationType);
		}
		assertStartIndexIsRowOffset((startIndex, limit) -> {
			UserRoleScopeOperationTypeSearchFilter filter = new UserRoleScopeOperationTypeSearchFilter();
			filter.setStartIndex(startIndex);
			filter.setLimit(limit);
			return dao().findUserRoleScopeOperationTypeFilters(filter);
		}, UserRoleScopeOperationType::getUuid);
	}
	
	@Test
	public void findStockOperationLinks_shouldFilterOnAllCriteria() {
		stockManagementService.setDao(dao());
		Result<StockOperationLinkDTO> result = stockManagementService.findStockOperationLinks(UUID.randomUUID().toString());
	}
	
	@Test
	public void getStockInventory_shouldFilterOnAllCriteria() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = entityUtil.newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setFactor(BigDecimal.valueOf(2));
		dao().saveStockItemPackagingUOM(packagingUom);
		
		StockBatch stockBatch = eu().newStockBatch(dao(), stockItem);
		dao().saveStockBatch(stockBatch);
		
		StockItemTransaction so = eu().newStockItemTransaction(dao(), stockItem, stockBatch, packagingUom);
		so.setQuantity(BigDecimal.valueOf(10));
		dao().saveStockItemTransaction(so);
		
		StockItemInventorySearchFilter filter = new StockItemInventorySearchFilter();
		List<StockItemInventorySearchFilter.ItemGroupFilter> itemsToSearch = new ArrayList<>();
		StockItemInventorySearchFilter.ItemGroupFilter itemGroupFilter = new StockItemInventorySearchFilter.ItemGroupFilter(
		        Arrays.asList(so.getParty().getId()), so.getStockItem().getId(), so.getStockBatch().getId());
		itemsToSearch.add(itemGroupFilter);
		filter.setItemGroupFilters(itemsToSearch);
		Result<StockItemInventory> result = stockManagementService.getStockInventory(filter, null);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		assertTrue(result.getData().get(0).getQuantity().setScale(2, BigDecimal.ROUND_HALF_EVEN)
		        .compareTo(so.getQuantity().multiply(BigDecimal.valueOf(2))) == 0);
		
		filter.setDoSetQuantityUoM(true);
		result = stockManagementService.getStockInventory(filter, null);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		//assertEquals(result.getData().get(0).getQuantity().setScale(2, BigDecimal.ROUND_HALF_EVEN),so.getQuantity().setScale(2, BigDecimal.ROUND_HALF_EVEN).multiply(packagingUom.getFactor()));
		//assertTrue(result.getData().get(0).getQuantity().setScale(2, BigDecimal.ROUND_HALF_EVEN).compareTo(so.getQuantity().setScale(2, BigDecimal.ROUND_HALF_EVEN)) == 0);
	}
	
	@Test
	public void getStockInventory_shouldReturnAllItemsWhenItemGroupFiltersAreNotRequired() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		dao().saveStockItemPackagingUOM(packagingUom);
		StockBatch stockBatch = eu().newStockBatch(dao(), stockItem);
		dao().saveStockBatch(stockBatch);
		StockItemTransaction transaction = eu().newStockItemTransaction(dao(), stockItem, stockBatch, packagingUom);
		transaction.setQuantity(BigDecimal.TEN);
		dao().saveStockItemTransaction(transaction);
		
		StockItemInventorySearchFilter filter = new StockItemInventorySearchFilter();
		filter.setRequireItemGroupFilters(false);
		StockInventoryResult result = stockManagementService.getStockInventory(filter, null);
		
		assertTrue(result.getData().stream().anyMatch(p -> p.getStockItemId().equals(stockItem.getId())
		        && p.getPartyId().equals(transaction.getParty().getId()) && p.getStockBatchId().equals(stockBatch.getId())));
	}
	
	@Test
	public void getStockInventory_shouldApplyRecordPrivilegesWithoutItemGroupFilters() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		dao().saveStockItemPackagingUOM(packagingUom);
		StockBatch stockBatch = eu().newStockBatch(dao(), stockItem);
		dao().saveStockBatch(stockBatch);
		StockItemTransaction transaction = eu().newStockItemTransaction(dao(), stockItem, stockBatch, packagingUom);
		dao().saveStockItemTransaction(transaction);
		
		StockItemInventorySearchFilter filter = new StockItemInventorySearchFilter();
		filter.setRequireItemGroupFilters(false);
		
		RecordPrivilegeFilter allowed = new RecordPrivilegeFilter();
		allowed.setLocationId(transaction.getParty().getLocation().getId());
		StockInventoryResult allowedResult = stockManagementService.getStockInventory(filter,
		    new HashSet<>(Arrays.asList(allowed)));
		assertTrue(allowedResult.getData().stream().anyMatch(p -> p.getStockItemId().equals(stockItem.getId())));
		
		Location otherLocation = new Location();
		otherLocation.setName("Other inventory privilege location");
		otherLocation.setDescription("Used by getStockInventory_shouldApplyRecordPrivilegesWithoutItemGroupFilters");
		Context.getLocationService().saveLocation(otherLocation);
		Party otherParty = new Party();
		otherParty.setLocation(otherLocation);
		otherParty.setCreator(eu().getUser());
		otherParty.setDateCreated(new Date());
		dao().saveParty(otherParty);
		
		RecordPrivilegeFilter denied = new RecordPrivilegeFilter();
		denied.setLocationId(otherLocation.getLocationId());
		StockInventoryResult deniedResult = stockManagementService.getStockInventory(filter,
		    new HashSet<>(Arrays.asList(denied)));
		assertFalse(deniedResult.getData().stream().anyMatch(p -> p.getStockItemId().equals(stockItem.getId())));
	}
	
	@Test
	public void getStockInventory_shouldPageUnfilteredResultsAndCountThem() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		dao().saveStockItemPackagingUOM(packagingUom);
		StockBatch firstBatch = eu().newStockBatch(dao(), stockItem);
		dao().saveStockBatch(firstBatch);
		StockBatch secondBatch = eu().newStockBatch(dao(), stockItem);
		dao().saveStockBatch(secondBatch);
		dao().saveStockItemTransaction(eu().newStockItemTransaction(dao(), stockItem, firstBatch, packagingUom));
		dao().saveStockItemTransaction(eu().newStockItemTransaction(dao(), stockItem, secondBatch, packagingUom));
		
		StockItemInventorySearchFilter filter = new StockItemInventorySearchFilter();
		filter.setRequireItemGroupFilters(false);
		filter.setStartIndex(0);
		filter.setLimit(1);
		StockInventoryResult result = stockManagementService.getStockInventory(filter, null);
		
		assertEquals(1, result.getData().size());
		assertThat(result.getTotalRecordCount(), greaterThan(1L));
	}
	
	@Test
	public void getStockInventory_shouldUseStartIndexAsExactRowOffset() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		dao().saveStockItemPackagingUOM(packagingUom);
		StockBatch firstBatch = eu().newStockBatch(dao(), stockItem);
		dao().saveStockBatch(firstBatch);
		StockBatch secondBatch = eu().newStockBatch(dao(), stockItem);
		dao().saveStockBatch(secondBatch);
		StockBatch thirdBatch = eu().newStockBatch(dao(), stockItem);
		dao().saveStockBatch(thirdBatch);
		dao().saveStockItemTransaction(eu().newStockItemTransaction(dao(), stockItem, firstBatch, packagingUom));
		dao().saveStockItemTransaction(eu().newStockItemTransaction(dao(), stockItem, secondBatch, packagingUom));
		dao().saveStockItemTransaction(eu().newStockItemTransaction(dao(), stockItem, thirdBatch, packagingUom));
		
		StockItemInventorySearchFilter allFilter = new StockItemInventorySearchFilter();
		allFilter.setRequireItemGroupFilters(false);
		List<StockItemInventory> allRows = stockManagementService.getStockInventory(allFilter, null).getData();
		assertThat(allRows.size(), greaterThanOrEqualTo(3));
		
		StockItemInventorySearchFilter filter = new StockItemInventorySearchFilter();
		filter.setRequireItemGroupFilters(false);
		// A limit above 1 with an offset that is not a multiple of it, so a page number reads differently
		filter.setStartIndex(1);
		filter.setLimit(2);
		StockInventoryResult result = stockManagementService.getStockInventory(filter, null);
		
		assertEquals(allRows.subList(1, 3).stream().map(StockItemInventory::getStockBatchId).collect(Collectors.toList()),
		    result.getData().stream().map(StockItemInventory::getStockBatchId).collect(Collectors.toList()));
	}
	
	@Test
	public void getStockInventory_shouldIncludeStockItemUuidForUnfilteredRows() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		dao().saveStockItemPackagingUOM(packagingUom);
		StockBatch stockBatch = eu().newStockBatch(dao(), stockItem);
		dao().saveStockBatch(stockBatch);
		StockItemTransaction transaction = eu().newStockItemTransaction(dao(), stockItem, stockBatch, packagingUom);
		transaction.setQuantity(BigDecimal.TEN);
		dao().saveStockItemTransaction(transaction);
		
		StockItemInventorySearchFilter filter = new StockItemInventorySearchFilter();
		filter.setRequireItemGroupFilters(false);
		StockInventoryResult result = stockManagementService.getStockInventory(filter, null);
		
		assertTrue(result.getData().stream().anyMatch(
		    p -> stockItem.getId().equals(p.getStockItemId()) && stockItem.getUuid().equals(p.getStockItemUuid())));
	}
	
	@Test
	public void getStockInventory_shouldPageConsumptionInventory() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		dao().saveStockItemPackagingUOM(packagingUom);
		StockBatch stockBatch = eu().newStockBatch(dao(), stockItem);
		dao().saveStockBatch(stockBatch);
		StockItemTransaction transaction = eu().newStockItemTransaction(dao(), stockItem, stockBatch, packagingUom);
		transaction.setQuantity(BigDecimal.TEN);
		transaction.setDateCreated(DateUtils.addDays(new Date(), -1));
		dao().saveStockItemTransaction(transaction);
		
		StockItemInventorySearchFilter filter = new StockItemInventorySearchFilter();
		filter.setRequireItemGroupFilters(false);
		filter.setInventoryMode(StockItemInventorySearchFilter.InventoryMode.Consumption);
		filter.setStartDate(DateUtils.addDays(transaction.getDateCreated(), -1));
		filter.setEndDate(DateUtils.addDays(transaction.getDateCreated(), 1));
		filter.setStartIndex(0);
		filter.setLimit(1);
		StockInventoryResult result = stockManagementService.getStockInventory(filter, null);
		
		assertEquals(1, result.getData().size());
		assertThat(result.getTotalRecordCount(), greaterThanOrEqualTo(1L));
	}
	
	@Test
	public void findStockItemTransactions_shouldFilterOnAllCriteria() {
		stockManagementService.setDao(dao());
		StockItemTransaction so = eu().newStockItemTransaction(dao());
		so.setQuantity(BigDecimal.TEN);
		dao().saveStockItemTransaction(so);
		
		StockItemTransactionSearchFilter filter = new StockItemTransactionSearchFilter();
		filter.setStockItemId(so.getStockItem().getId());
		Result<StockItemTransactionDTO> result = dao().findStockItemTransactions(filter, null);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		assertTrue(
		    result.getData().get(0).getQuantity().setScale(2, BigDecimal.ROUND_HALF_EVEN).compareTo(so.getQuantity()) == 0);
		
		filter = new StockItemTransactionSearchFilter();
		filter.setUuid(so.getUuid());
		result = dao().findStockItemTransactions(filter, null);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		assertTrue(
		    result.getData().get(0).getQuantity().setScale(2, BigDecimal.ROUND_HALF_EVEN).compareTo(so.getQuantity()) == 0);
		assertEquals(result.getData().get(0).getUuid(), so.getUuid());
	}
	
	@Test
	public void findStockItemTransactions_shouldReturnPatientUuidWithoutGetPatientsPrivilege() {
		StockItemTransaction patientTransaction = eu().newStockItemTransaction(dao());
		patientTransaction.setPatient(eu().getPatient());
		dao().saveStockItemTransaction(patientTransaction);
		
		StockItemTransaction nonPatientTransaction = eu().newStockItemTransaction(dao(), patientTransaction.getStockItem(),
		    patientTransaction.getStockBatch(), patientTransaction.getStockItemPackagingUOM());
		nonPatientTransaction.setPatient(null);
		dao().saveStockItemTransaction(nonPatientTransaction);
		Context.flushSession();
		String expectedPatientUuid = eu().getPatient().getUuid();
		
		StockItemTransactionSearchFilter filter = new StockItemTransactionSearchFilter();
		filter.setStockItemId(patientTransaction.getStockItem().getId());
		
		Context.logout();
		Result<StockItemTransactionDTO> result;
		try {
			result = dao().findStockItemTransactions(filter, null);
		}
		finally {
			authenticate();
		}
		
		assertEquals(2, result.getData().size());
		assertEquals(expectedPatientUuid, result.getData().stream()
		        .filter(p -> p.getUuid().equals(patientTransaction.getUuid())).findFirst().get().getPatientUuid());
		assertNull(result.getData().stream().filter(p -> p.getUuid().equals(nonPatientTransaction.getUuid())).findFirst()
		        .get().getPatientUuid());
	}
	
	@Test
	public void dispenseStockItems() {
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = entityUtil.newStockItemPackagingUOM(dao(), false, stockItem);
		dao().saveStockItemPackagingUOM(packagingUom);
		
		StockBatch stockBatch = eu().newStockBatch(dao(), stockItem);
		dao().saveStockBatch(stockBatch);
		
		for (int i = 3; i > 0; i--) {
			StockItemTransaction stockItemTransaction = eu().newStockItemTransaction(dao(), stockItem, stockBatch,
			    packagingUom);
			stockItemTransaction.setQuantity(BigDecimal.valueOf(200));
			stockItemTransaction.setPatient(null);
			dao().saveStockItemTransaction(stockItemTransaction);
		}
		
		List<DispenseRequest> dispenseRequests = new ArrayList<>();
		DispenseRequest dispenseRequest = new DispenseRequest();
		dispenseRequest.setPatientId(eu().getPatient().getId());
		dispenseRequest.setLocationUuid(eu().getLocation().getUuid());
		dispenseRequest.setQuantity(BigDecimal.valueOf(50));
		dispenseRequest.setStockItemUuid(stockItem.getUuid());
		dispenseRequest.setOrderId(eu().getOrder().getId());
		dispenseRequest.setEncounterId(eu().getEncounter().getId());
		dispenseRequest.setStockBatchUuid(stockBatch.getUuid());
		dispenseRequest.setStockItemPackagingUOMUuid(packagingUom.getUuid());
		dispenseRequests.add(dispenseRequest);
		
		dispenseRequest = new DispenseRequest();
		dispenseRequest.setPatientId(eu().getPatient().getId());
		dispenseRequest.setLocationUuid(eu().getLocation().getUuid());
		dispenseRequest.setQuantity(BigDecimal.valueOf(100));
		dispenseRequest.setStockItemUuid(stockItem.getUuid());
		dispenseRequests.add(dispenseRequest);
		dispenseRequest.setOrderId(eu().getOrder().getId());
		dispenseRequest.setEncounterId(eu().getEncounter().getId());
		dispenseRequest.setStockBatchUuid(stockBatch.getUuid());
		dispenseRequest.setStockItemPackagingUOMUuid(packagingUom.getUuid());
		stockManagementService.setDao(dao());
		
		stockManagementService.dispenseStockItems(dispenseRequests);
		
		StockItemTransactionSearchFilter searchFilter = new StockItemTransactionSearchFilter();
		searchFilter.setPartyId(eu().getParty(dao()).getId());
		searchFilter.setStockItemId(stockItem.getId());
		
		Result<StockItemTransactionDTO> result = dao().findStockItemTransactions(searchFilter, null);
		assertThat(result.getData().size(), greaterThanOrEqualTo(4));
		List<StockItemTransactionDTO> entity = result.getData().stream()
		        .filter(p -> dispenseRequests.get(0).getPatientId().equals(p.getPatientId())).collect(Collectors.toList());
		assertEquals(entity.size(), 2);
		assertTrue(entity.stream().anyMatch(p -> dispenseRequests.stream().anyMatch(x -> p.getQuantity()
		        .multiply(BigDecimal.valueOf(-1)).setScale(2, BigDecimal.ROUND_HALF_EVEN).compareTo(x.getQuantity()) == 0)));
	}
	
	@Test
	public void importStockItems() throws Exception {
		URL resource = getClass().getClassLoader().getResource(EntityUtil.STOCK_ITEMS_IMPORT_CSV);
		Path path = Paths.get(resource.toURI()).toFile().toPath();
		StockItemImportJob importJob = new StockItemImportJob(path, false);
		importJob.execute();
		ImportResult importResult = (ImportResult) importJob.getResult();
		if (!importResult.getSuccess()) {
			throw new Exception(String.join(", ", importResult.getErrors()));
		}
		assertTrue(importResult.getSuccess());
		
		StockItemSearchFilter stockItemSearchFilter = new StockItemSearchFilter();
		stockItemSearchFilter.setIncludeVoided(true);
		Result<StockItemDTO> stockItemDTOs = dao().findStockItems(stockItemSearchFilter);
		
		assertEquals(5, stockItemDTOs.getData().size());
		Optional<StockItemDTO> stockItemOptional = stockItemDTOs.getData().stream().filter(p -> p.getDrugId().equals(2))
		        .findFirst();
		assertTrue("Drug Stock item is present", stockItemOptional.isPresent());
		StockItemDTO stockItem = stockItemOptional.get();
		assertTrue(stockItem.getHasExpiration());
		assertEquals(stockItem.getCommonName(), "TEST 2");
		assertNull(stockItem.getAcronym());
		assertEquals(stockItem.getPreferredVendorName(), "National Medical Stores");
		assertEquals(stockItem.getDispensingUnitId(), (Integer) 20);
		assertEquals(stockItem.getDispensingUnitPackagingConceptId(), (Integer) 20);
		assertEquals(stockItem.getReorderLevel().compareTo(BigDecimal.valueOf(50)), 0);
		assertEquals(stockItem.getReorderLevelConceptId(), (Integer) 20);
		assertEquals(stockItem.getPurchasePrice().compareTo(BigDecimal.valueOf(13)), 0);
		assertEquals(stockItem.getPurchasePriceConceptId(), (Integer) 20);
		
		stockItemOptional = stockItemDTOs.getData().stream().filter(p -> p.getConceptId().equals(5497)).findFirst();
		assertTrue("Concenpt Stock item is present", stockItemOptional.isPresent());
		stockItem = stockItemOptional.get();
		assertFalse(stockItem.getHasExpiration());
		assertEquals(stockItem.getCommonName(), "TEST 2");
		assertNull(stockItem.getAcronym());
		assertEquals(stockItem.getPreferredVendorName(), "Uganda Medical Stores");
		assertEquals(stockItem.getDispensingUnitId(), (Integer) 20);
		assertEquals(stockItem.getDispensingUnitPackagingConceptId(), (Integer) 20);
		assertEquals(stockItem.getReorderLevel().compareTo(BigDecimal.valueOf(50)), 0);
		assertEquals(stockItem.getReorderLevelConceptId(), (Integer) 20);
		assertEquals(stockItem.getPurchasePrice().compareTo(BigDecimal.valueOf(13)), 0);
		assertEquals(stockItem.getPurchasePriceConceptId(), (Integer) 20);
		
	}
	
	@Test
	public void importStockItems_shouldPreferAVendorWhoseNameMatchesExactly() throws Exception {
		saveStockSource("Acme Supplies", "ACS");
		saveStockSource("Acme", "ACM");
		Path path = Files.createTempFile("stock-items", ".csv");
		Files.write(path, Collections.singletonList("2,456,yes,7,6,20,20,1,TEST 2,,Acme,50,20,13,20,ACM-001"));
		
		StockItemImportJob importJob = new StockItemImportJob(path, false);
		importJob.execute();
		
		ImportResult importResult = (ImportResult) importJob.getResult();
		assertTrue(String.join(", ", importResult.getErrors()), importResult.getSuccess());
		StockItemSearchFilter filter = new StockItemSearchFilter();
		filter.setIncludeVoided(true);
		StockItemDTO stockItem = dao().findStockItems(filter).getData().stream().filter(p -> p.getDrugId().equals(2))
		        .findFirst().get();
		assertEquals("Acme", stockItem.getPreferredVendorName());
	}
	
	private void saveStockSource(String name, String acronym) {
		StockSource stockSource = eu().newStockSource(dao());
		stockSource.setName(name);
		stockSource.setAcronym(acronym);
		stockSourceDAO.saveStockSource(stockSource);
	}
	
	private void deleteAllStockItems() {
		DbSession session = dao().getSession();
		Query query = session.createQuery("delete from stockmanagement.StockItem");
		query.executeUpdate();
	}
	
	@Test
	public void getStockItemByDrug() {
		deleteAllStockItems();
		Context.flushSession();
		Context.flushSession();
		
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		stockManagementService.setDao(dao());
		List<StockItem> stockItemLeft = stockManagementService.getStockItemByDrug(stockItem.getDrug().getId());
		assertNotNull(stockItemLeft);
		assertTrue(
		    stockItemLeft.stream().map(StockItem::getUuid).collect(Collectors.toList()).contains(stockItem.getUuid()));
	}
	
	@Test
	public void getStockItemByConcept() {
		StockItem stockItem = eu().newStockItem(dao(), true);
		stockItem.setDrug(null);
		dao().saveStockItem(stockItem);
		
		stockManagementService.setDao(dao());
		List<StockItem> stockItemLeft = stockManagementService.getStockItemByConcept(stockItem.getConcept().getId());
		assertNotNull(stockItemLeft);
		assertTrue(
		    stockItemLeft.stream().map(StockItem::getUuid).collect(Collectors.toList()).contains(stockItem.getUuid()));
	}
	
	@Test
	public void getStockItemPackagingUOMByConcept() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setFactor(BigDecimal.valueOf(2));
		dao().saveStockItemPackagingUOM(packagingUom);
		
		StockItemPackagingUOM packagingUomLeft = stockManagementService.getStockItemPackagingUOMByConcept(stockItem.getId(),
		    packagingUom.getPackagingUom().getConceptId());
		assertNotNull(packagingUomLeft);
		assertEquals(packagingUom.getUuid(), packagingUomLeft.getUuid());
	}
	
	@Test
	public void getStockItemPackagingUOMByConceptStockItemIdAndConceptUuid() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setFactor(BigDecimal.valueOf(2));
		dao().saveStockItemPackagingUOM(packagingUom);
		
		StockItemPackagingUOM packagingUomLeft = stockManagementService.getStockItemPackagingUOMByConcept(stockItem.getId(),
		    packagingUom.getPackagingUom().getUuid());
		assertNotNull(packagingUomLeft);
		assertEquals(packagingUom.getUuid(), packagingUomLeft.getUuid());
	}
	
	@Test
	public void getStockItemPackagingUOMByConceptByStockItemUuidAndConceptId() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setFactor(BigDecimal.valueOf(2));
		dao().saveStockItemPackagingUOM(packagingUom);
		
		StockItemPackagingUOM packagingUomLeft = stockManagementService
		        .getStockItemPackagingUOMByConcept(stockItem.getUuid(), packagingUom.getPackagingUom().getConceptId());
		assertNotNull(packagingUomLeft);
		assertEquals(packagingUom.getUuid(), packagingUomLeft.getUuid());
	}
	
	@Test
	public void getStockItemPackagingUOMByConceptByStockItemUuidAndConceptUuid() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setFactor(BigDecimal.valueOf(2));
		dao().saveStockItemPackagingUOM(packagingUom);
		
		StockItemPackagingUOM packagingUomLeft = stockManagementService
		        .getStockItemPackagingUOMByConcept(stockItem.getUuid(), packagingUom.getPackagingUom().getUuid());
		assertNotNull(packagingUomLeft);
		assertEquals(packagingUom.getUuid(), packagingUomLeft.getUuid());
	}
	
	@Test
	public void getOrderItemsByOrderByOrderIds() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setFactor(BigDecimal.valueOf(2));
		dao().saveStockItemPackagingUOM(packagingUom);
		//Given
		OrderItem orderItem = eu().newOrderItem(dao(), stockItem, packagingUom);
		dao().saveOrderItem(orderItem);
		List<OrderItem> orderItems = stockManagementService.getOrderItemsByOrder(orderItem.getOrder().getId());
		assertNotNull(orderItems);
		assertEquals(orderItems.size(), 1);
		assertEquals(orderItems.get(0).getUuid(), orderItem.getUuid());
	}
	
	@Test
	public void getOrderItemsByEncounterByEncounterIds() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setFactor(BigDecimal.valueOf(2));
		dao().saveStockItemPackagingUOM(packagingUom);
		//Given
		OrderItem orderItem = eu().newOrderItem(dao(), stockItem, packagingUom);
		dao().saveOrderItem(orderItem);
		List<OrderItem> orderItems = stockManagementService
		        .getOrderItemsByEncounter(orderItem.getOrder().getEncounter().getEncounterId());
		assertNotNull(orderItems);
		assertEquals(orderItems.size(), 1);
		assertEquals(orderItems.get(0).getUuid(), orderItem.getUuid());
	}
	
	private void updateOrderScheduledDate(Order order, Date scheduledDate) {
		DbSession session = dao().getSession();
		Query query = session.createQuery("Update Order set scheduledDate = :scheduledDate where orderId = :orderId");
		query.setParameter("scheduledDate", scheduledDate);
		query.setParameter("orderId", order.getOrderId());
		query.executeUpdate();
		Context.flushSession();
		Context.flushSession();
	}
	
	@Test
	public void findOrderItems() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setFactor(BigDecimal.valueOf(2));
		dao().saveStockItemPackagingUOM(packagingUom);
		//Given
		Party party = eu().getParty(dao());
		
		OrderItem orderItem = eu().newOrderItem(dao(), stockItem, packagingUom);
		//
		orderItem.setCreatedFrom(party.getLocation());
		orderItem.setFulfilmentLocation(party.getLocation());
		orderItem.setVoided(false);
		dao().saveOrderItem(orderItem);
		
		Date scheduledDate = OpenmrsUtil.firstSecondOfDay(new Date());
		updateOrderScheduledDate(orderItem.getOrder(), scheduledDate);
		
		OrderItemSearchFilter filter = new OrderItemSearchFilter();
		filter.setLimit(10);
		filter.setStartIndex(0);
		Result<OrderItemDTO> result = stockManagementService.findOrderItems(filter, null);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		assertEquals(result.getData().get(0).getUuid(), orderItem.getUuid());
		
		filter = new OrderItemSearchFilter();
		filter.setId(orderItem.getId());
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setId(Integer.MAX_VALUE);
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setEncounterIds(Arrays.asList(orderItem.getOrder().getEncounter().getEncounterId()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setEncounterIds(Arrays.asList(Integer.MAX_VALUE));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setEncounterUuids(Arrays.asList(orderItem.getOrder().getEncounter().getUuid()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setEncounterUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setUuid(orderItem.getUuid());
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setUuid(UUID.randomUUID().toString());
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setOrderDateMin(DateUtils.addDays(scheduledDate, 1));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setOrderDateMax(scheduledDate);
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setOrderDateMax(DateUtils.addDays(scheduledDate, -1));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setOrderIds(Arrays.asList(orderItem.getOrder().getId()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setOrderIds(Arrays.asList(Integer.MAX_VALUE));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setOrderUuids(Arrays.asList(orderItem.getOrder().getUuid()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setOrderUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setOrderNumber(orderItem.getOrder().getOrderNumber());
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setOrderNumber(
		    orderItem.getOrder().getOrderNumber().substring(0, orderItem.getOrder().getOrderNumber().length() - 1));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setOrderNumber(UUID.randomUUID().toString());
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setPatientIds(Arrays.asList(orderItem.getOrder().getPatient().getId()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setPatientIds(Arrays.asList(Integer.MAX_VALUE));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setStockItemIds(Arrays.asList(stockItem.getId()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setStockItemIds(Arrays.asList(Integer.MAX_VALUE));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setStockItemUuids(Arrays.asList(orderItem.getStockItem().getUuid()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setStockItemUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setDrugIds(Arrays.asList(stockItem.getDrug().getId()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setDrugIds(Arrays.asList(Integer.MAX_VALUE));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setDrugUuids(Arrays.asList(stockItem.getDrug().getUuid()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setDrugUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setConceptIds(Arrays.asList(stockItem.getConcept().getId()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setConceptIds(Arrays.asList(Integer.MAX_VALUE));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setConceptUuids(Arrays.asList(stockItem.getConcept().getUuid()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setConceptUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setDrugIds(Arrays.asList(stockItem.getDrug().getId()));
		filter.setConceptUuids(Arrays.asList(stockItem.getConcept().getUuid()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setSearchEitherDrugOrConceptStockItems(true);
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setConceptUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setDrugIds(Arrays.asList(Integer.MAX_VALUE));
		filter.setConceptUuids(Arrays.asList(stockItem.getConcept().getUuid()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setConceptUuids(Arrays.asList(UUID.randomUUID().toString()));
		filter.setConceptUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setCreatedFromLocationIds(Arrays.asList(orderItem.getCreatedFrom().getId()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setCreatedFromLocationIds(Arrays.asList(Integer.MAX_VALUE));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setCreatedFromLocationUuids(Arrays.asList(orderItem.getCreatedFrom().getUuid()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setCreatedFromLocationUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setFulfilmentLocationIds(Arrays.asList(orderItem.getFulfilmentLocation().getId()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setFulfilmentLocationIds(Arrays.asList(Integer.MAX_VALUE));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setFulfilmentLocationUuids(Arrays.asList(orderItem.getFulfilmentLocation().getUuid()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setFulfilmentLocationUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setCreatedFromPartyUuids(Arrays.asList(party.getUuid()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setCreatedFromPartyUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setCreatedFromPartyUuids(Arrays.asList(party.getUuid()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setCreatedFromPartyUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new OrderItemSearchFilter();
		filter.setId(orderItem.getId());
		filter.setUuid(orderItem.getUuid());
		filter.setOrderIds(Arrays.asList(orderItem.getOrder().getId()));
		filter.setOrderNumber(orderItem.getOrder().getOrderNumber());
		filter.setPatientIds(Arrays.asList(orderItem.getOrder().getPatient().getId()));
		filter.setStockItemIds(Arrays.asList(stockItem.getId()));
		filter.setStockItemUuids(Arrays.asList(orderItem.getStockItem().getUuid()));
		filter.setDrugIds(Arrays.asList(stockItem.getDrug().getId()));
		filter.setDrugUuids(Arrays.asList(stockItem.getDrug().getUuid()));
		filter.setConceptIds(Arrays.asList(stockItem.getConcept().getId()));
		filter.setConceptUuids(Arrays.asList(stockItem.getConcept().getUuid()));
		filter.setSearchEitherDrugOrConceptStockItems(true);
		filter.setCreatedFromLocationIds(Arrays.asList(orderItem.getCreatedFrom().getId()));
		filter.setCreatedFromLocationUuids(Arrays.asList(orderItem.getCreatedFrom().getUuid()));
		filter.setFulfilmentLocationIds(Arrays.asList(orderItem.getFulfilmentLocation().getId()));
		filter.setFulfilmentLocationUuids(Arrays.asList(orderItem.getFulfilmentLocation().getUuid()));
		filter.setCreatedFromPartyUuids(Arrays.asList(party.getUuid()));
		filter.setEncounterIds(Arrays.asList(orderItem.getOrder().getEncounter().getEncounterId()));
		filter.setEncounterUuids(Arrays.asList(orderItem.getOrder().getEncounter().getUuid()));
		filter.setCreatedFromPartyUuids(Arrays.asList(party.getUuid()));
		filter.setOrderDateMin(scheduledDate);
		filter.setOrderDateMax(scheduledDate);
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(orderItem.getUuid())));
		
		filter.setId(Integer.MAX_VALUE);
		result = stockManagementService.findOrderItems(filter, null);
		assertTrue(result.getData().isEmpty());
	}
	
	@Test
	public void findStockRules() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setFactor(BigDecimal.valueOf(2));
		dao().saveStockItemPackagingUOM(packagingUom);
		
		StockRule stockRule = eu().newStockRule(dao(), stockItem, packagingUom);
		stockRule.setVoided(false);
		stockRule.setEnabled(true);
		dao().saveStockRule(stockRule);
		
		StockRuleSearchFilter filter = new StockRuleSearchFilter();
		filter.setLimit(10);
		filter.setStartIndex(0);
		Result<StockRuleDTO> result = stockManagementService.findStockRules(filter, null);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		assertEquals(result.getData().get(0).getUuid(), stockRule.getUuid());
		
		filter = new StockRuleSearchFilter();
		filter.setId(stockRule.getId());
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter.setId(Integer.MAX_VALUE);
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new StockRuleSearchFilter();
		filter.setEnabled(true);
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter.setEnabled(false);
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new StockRuleSearchFilter();
		filter.setHasNotificationRoleSet(true);
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter.setHasNotificationRoleSet(false);
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new StockRuleSearchFilter();
		filter.setUuids(Arrays.asList(stockRule.getUuid()));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter.setUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new StockRuleSearchFilter();
		filter.setStockItemUuids(Arrays.asList(stockItem.getUuid()));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter.setStockItemUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new StockRuleSearchFilter();
		filter.setLocationUuids(Arrays.asList(entityUtil.getLocation().getUuid()));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter.setLocationUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new StockRuleSearchFilter();
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter.setLastEvaluationMin(DateUtils.addDays(stockRule.getLastEvaluation(), 1));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new StockRuleSearchFilter();
		filter.setLastEvaluationMin(stockRule.getLastEvaluation());
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter.setLastEvaluationMax(DateUtils.addDays(stockRule.getLastEvaluation(), -1));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new StockRuleSearchFilter();
		filter.setLastEvaluationMax(stockRule.getLastEvaluation());
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter = new StockRuleSearchFilter();
		filter.setNextEvaluationMin(DateUtils.addDays(stockRule.getNextEvaluation(), 1));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new StockRuleSearchFilter();
		filter.setNextEvaluationMin(stockRule.getNextEvaluation());
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter.setNextEvaluationMax(DateUtils.addDays(stockRule.getNextEvaluation(), -1));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new StockRuleSearchFilter();
		filter.setNextEvaluationMax(stockRule.getNextEvaluation());
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter = new StockRuleSearchFilter();
		filter.setLastActionDateMin(DateUtils.addDays(stockRule.getLastActionDate(), 1));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new StockRuleSearchFilter();
		filter.setLastActionDateMin(stockRule.getLastActionDate());
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter.setLastActionDateMax(DateUtils.addDays(stockRule.getLastActionDate(), -1));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new StockRuleSearchFilter();
		filter.setLastActionDateMax(stockRule.getLastActionDate());
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter = new StockRuleSearchFilter();
		filter.setId(stockRule.getId());
		filter.setUuids(Arrays.asList(stockRule.getUuid()));
		filter.setStockItemUuids(Arrays.asList(stockItem.getUuid()));
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(stockRule.getUuid())));
		
		filter.setId(Integer.MAX_VALUE);
		result = stockManagementService.findStockRules(filter, null);
		assertTrue(result.getData().isEmpty());
	}
	
	@Test
	public void findBatchJobs() {
		stockManagementService.setDao(dao());
		BatchJobDTO batchJobDTO = new BatchJobDTO();
		batchJobDTO.setBatchJobType(BatchJobType.Report);
		batchJobDTO.setDescription("Stock Receipt Report");
		StringBuilder parameters = new StringBuilder();
		String newLine = "\r\n";
		parameters.append("param.report: " + "STOCK_RECEIPT_REPORT");
		parameters.append(newLine);
		parameters.append("param.StartDate.description: Starting");
		parameters.append(newLine);
		Date date = DateUtils.addDays(new Date(), 90);
		parameters.append("param.StartDate.value.desc: " + DateFormatUtils.format(date, "dd-MMM-yyyy"));
		parameters.append(newLine);
		parameters.append("param.StartDate.value: " + DateFormatUtils.format(date, "yyyy-MM-dd'T'HH:mm:ss.SSSZ"));
		parameters.append(newLine);
		parameters.append("param.EndDate.description: Ending");
		parameters.append(newLine);
		date = new Date();
		parameters.append("param.EndDate.value.desc: " + DateFormatUtils.format(date, "dd-MMM-yyyy"));
		parameters.append(newLine);
		parameters.append("param.EndDate.value: " + DateFormatUtils.format(date, "yyyy-MM-dd'T'HH:mm:ss.SSSZ"));
		parameters.append(newLine);
		parameters.append("param.StockItemCategory.description: Stock Item Category");
		parameters.append(newLine);
		date = new Date();
		parameters.append("param.StockItemCategory.value.desc: Cough Syrup");
		parameters.append(newLine);
		parameters.append("param.StockItemCategory.value: 0cbe2ed3-cd5f-4f46-9459-26127c9265ab");
		parameters.append(newLine);
		parameters.append("param.Location.description: Location");
		parameters.append(newLine);
		date = new Date();
		parameters.append("param.Location.value.desc: Unknown Location");
		parameters.append(newLine);
		parameters.append("param.Location.value: 8d6c993e-c2cc-11de-8d13-0010c6dffd0f");
		parameters.append(newLine);
		parameters.append("param.ChildLocations.description: Include Child Locations");
		parameters.append(newLine);
		date = new Date();
		parameters.append("param.ChildLocations.value.desc: Yes");
		parameters.append(newLine);
		parameters.append("param.ChildLocations.value: true");
		parameters.append(newLine);
		batchJobDTO.setParameters(parameters.toString());
		batchJobDTO.setLocationScopeUuid("8d6c993e-c2cc-11de-8d13-0010c6dffd0f");
		batchJobDTO.setPrivilegeScope(Privileges.APP_STOCKMANAGEMENT_REPORTS);
		BatchJobDTO batchJob = stockManagementService.saveBatchJob(batchJobDTO);
		
		Location location = Context.getLocationService().getLocationByUuid("8d6c993e-c2cc-11de-8d13-0010c6dffd0f");
		
		BatchJobSearchFilter filter = new BatchJobSearchFilter();
		filter.setLimit(10);
		filter.setStartIndex(0);
		Result<BatchJobDTO> result = stockManagementService.findBatchJobs(filter, null);
		assertThat(result.getData().size(), greaterThanOrEqualTo(1));
		assertEquals(result.getData().get(0).getUuid(), batchJob.getUuid());
		
		filter = new BatchJobSearchFilter();
		filter.setBatchJobIds(Arrays.asList(batchJob.getId()));
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(batchJob.getUuid())));
		
		filter.setBatchJobIds(Arrays.asList(Integer.MAX_VALUE));
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new BatchJobSearchFilter();
		filter.setBatchJobUuids(Arrays.asList(batchJob.getUuid()));
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(batchJob.getUuid())));
		
		filter.setBatchJobUuids(Arrays.asList(UUID.randomUUID().toString()));
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new BatchJobSearchFilter();
		filter.setParameters(batchJob.getParameters());
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(batchJob.getUuid())));
		
		filter.setParameters(UUID.randomUUID().toString());
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new BatchJobSearchFilter();
		filter.setPrivilegeScope(batchJob.getPrivilegeScope());
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(batchJob.getUuid())));
		
		filter.setPrivilegeScope(UUID.randomUUID().toString());
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new BatchJobSearchFilter();
		filter.setLocationScopeIds(Arrays.asList(location.getId()));
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(batchJob.getUuid())));
		
		filter.setLocationScopeIds(Arrays.asList(Integer.MAX_VALUE));
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new BatchJobSearchFilter();
		filter.setBatchJobType(BatchJobType.Report);
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(batchJob.getUuid())));
		
		filter.setBatchJobType(BatchJobType.Other);
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new BatchJobSearchFilter();
		filter.setBatchJobStatus(Arrays.asList(BatchJobStatus.Pending));
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(batchJob.getUuid())));
		
		filter.setBatchJobStatus(Arrays.asList(BatchJobStatus.Cancelled));
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new BatchJobSearchFilter();
		filter.setDateCreatedMin(batchJob.getDateCreated());
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(batchJob.getUuid())));
		
		filter.setDateCreatedMin(DateUtils.addDays(batchJob.getDateCreated(), 1));
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new BatchJobSearchFilter();
		filter.setDateCreatedMax(batchJob.getDateCreated());
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(batchJob.getUuid())));
		
		filter.setDateCreatedMax(DateUtils.addDays(batchJob.getDateCreated(), -1));
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().isEmpty());
		
		filter = new BatchJobSearchFilter();
		
		filter.setBatchJobIds(Arrays.asList(batchJob.getId()));
		filter.setBatchJobUuids(Arrays.asList(batchJob.getUuid()));
		filter.setParameters(batchJob.getParameters());
		filter.setPrivilegeScope(batchJob.getPrivilegeScope());
		filter.setLocationScopeIds(Arrays.asList(location.getId()));
		filter.setBatchJobType(BatchJobType.Report);
		filter.setBatchJobStatus(Arrays.asList(BatchJobStatus.Pending));
		filter.setDateCreatedMin(batchJob.getDateCreated());
		filter.setDateCreatedMax(batchJob.getDateCreated());
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().stream().anyMatch(p -> p.getUuid().equalsIgnoreCase(batchJob.getUuid())));
		
		filter.setBatchJobIds(Arrays.asList(Integer.MAX_VALUE));
		result = stockManagementService.findBatchJobs(filter, null);
		assertTrue(result.getData().isEmpty());
	}
	
	private StockSource createNonVoidedStockSource() {
		StockSource stockSource = eu().newStockSource(dao());
		stockSource.setVoided(false);
		stockSourceDAO.saveStockSource(stockSource);
		return stockSource;
	}
	
	private StockItemPackagingUomReference createReferenceForServiceTests() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setVoided(false);
		packagingUom.setFactor(BigDecimal.valueOf(30));
		dao().saveStockItemPackagingUOM(packagingUom);
		
		StockSource stockSource = createNonVoidedStockSource();
		
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode("M221680001EP30T");
		reference.setName("UNHTS packaging reference");
		reference.setDescription("UNHTS packaging reference description");
		return stockManagementService.saveStockItemPackagingUomReference(reference);
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldSaveReferenceWithAllProperties() {
		StockItemPackagingUomReference savedReference = createReferenceForServiceTests();
		assertNotNull(savedReference);
		assertNotNull(savedReference.getUuid());
		
		Context.flushSession();
		Context.clearSession();
		
		StockItemPackagingUomReference fetched = stockManagementService
		        .getStockItemPackagingUomReferenceByUuid(savedReference.getUuid());
		assertNotNull(fetched);
		assertEquals("M221680001EP30T", fetched.getStockReferenceCode());
		assertEquals("UNHTS packaging reference", fetched.getName());
		assertEquals("UNHTS packaging reference description", fetched.getDescription());
		assertNotNull(fetched.getStockItemPackagingUOM());
		assertEquals(0, fetched.getStockItemPackagingUOM().getFactor().compareTo(BigDecimal.valueOf(30)));
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectNonExistentPackagingUom() {
		stockManagementService.setDao(dao());
		StockSource stockSource = createNonVoidedStockSource();
		
		StockItemPackagingUOM nonExistentPackagingUom = new StockItemPackagingUOM();
		nonExistentPackagingUom.setUuid("non-existent-packaging-uom-uuid");
		
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(nonExistentPackagingUom);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode("M221680001EP30T");
		
		try {
			stockManagementService.saveStockItemPackagingUomReference(reference);
			fail("Expected an APIException to be thrown");
		}
		catch (APIException e) {
			assertThat(e.getMessage(), containsString("packaging UOM"));
		}
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectMissingStockSource() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setVoided(false);
		dao().saveStockItemPackagingUOM(packagingUom);
		
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setStockReferenceCode("M221680001EP30T");
		
		try {
			stockManagementService.saveStockItemPackagingUomReference(reference);
			fail("Expected an APIException to be thrown");
		}
		catch (APIException e) {
			assertThat(e.getMessage(), containsString("Stock source"));
		}
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectBlankReferenceCode() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setVoided(false);
		dao().saveStockItemPackagingUOM(packagingUom);
		
		StockSource stockSource = createNonVoidedStockSource();
		
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode("   ");
		
		try {
			stockManagementService.saveStockItemPackagingUomReference(reference);
			fail("Expected an APIException to be thrown");
		}
		catch (APIException e) {
			assertThat(e.getMessage(), containsString("Stock reference code is required"));
		}
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectDuplicateActiveSourceAndCode() {
		StockItemPackagingUomReference savedReference = createReferenceForServiceTests();
		
		StockItemPackagingUomReference duplicate = new StockItemPackagingUomReference();
		duplicate.setStockItemPackagingUOM(savedReference.getStockItemPackagingUOM());
		duplicate.setReferenceSource(savedReference.getReferenceSource());
		duplicate.setStockReferenceCode("M221680001EP30T");
		
		try {
			stockManagementService.saveStockItemPackagingUomReference(duplicate);
			fail("Expected an APIException to be thrown");
		}
		catch (APIException e) {
			// the search stops finding dormant references, so the message names the reference
			// that holds the code
			assertThat(e.getMessage(), containsString("already exists"));
			assertThat(e.getMessage(), containsString(savedReference.getUuid()));
		}
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldAllowSameCodeFromDifferentSource() {
		StockItemPackagingUomReference savedReference = createReferenceForServiceTests();
		
		StockSource otherSource = createNonVoidedStockSource();
		StockItemPackagingUomReference otherNamespaceReference = new StockItemPackagingUomReference();
		otherNamespaceReference.setStockItemPackagingUOM(savedReference.getStockItemPackagingUOM());
		otherNamespaceReference.setReferenceSource(otherSource);
		otherNamespaceReference.setStockReferenceCode("M221680001EP30T");
		
		StockItemPackagingUomReference saved = stockManagementService
		        .saveStockItemPackagingUomReference(otherNamespaceReference);
		assertNotNull(saved);
		assertNotNull(saved.getUuid());
	}
	
	@Test
	public void getStockItemPackagingUomByReference_shouldResolvePackagingUomFromSourceAndCode() {
		StockItemPackagingUomReference savedReference = createReferenceForServiceTests();
		
		StockItemPackagingUOM resolved = stockManagementService
		        .getStockItemPackagingUomByReference(savedReference.getReferenceSource(), "M221680001EP30T");
		assertNotNull(resolved);
		assertEquals(0, resolved.getFactor().compareTo(BigDecimal.valueOf(30)));
	}
	
	@Test
	public void getStockItemPackagingUomByReference_shouldReturnNullWhenNoReferenceExists() {
		stockManagementService.setDao(dao());
		StockSource stockSource = createNonVoidedStockSource();
		StockItemPackagingUOM resolved = stockManagementService.getStockItemPackagingUomByReference(stockSource,
		    "UNKNOWN-CODE");
		assertNull(resolved);
	}
	
	@Test
	public void getStockItemPackagingUomReferencesBySourceAndCode_shouldReturnEmptyListForUnknownSource() {
		stockManagementService.setDao(dao());
		List<StockItemPackagingUomReference> references = stockManagementService
		        .getStockItemPackagingUomReferencesBySourceAndCode("unknown-source-uuid", "M221680001EP30T");
		assertNotNull(references);
		assertTrue(references.isEmpty());
	}
	
	@Test
	public void getStockItemPackagingUomReferencesByPackagingUom_shouldReturnReferencesOfThePackagingUom() {
		StockItemPackagingUomReference savedReference = createReferenceForServiceTests();
		
		List<StockItemPackagingUomReference> references = stockManagementService
		        .getStockItemPackagingUomReferencesByPackagingUom(savedReference.getStockItemPackagingUOM().getUuid(),
		            false);
		assertNotNull(references);
		assertEquals(1, references.size());
		assertEquals(savedReference.getUuid(), references.get(0).getUuid());
	}
	
	@Test
	public void voidStockItemPackagingUomReference_shouldVoidTheReference() {
		StockItemPackagingUomReference savedReference = createReferenceForServiceTests();
		
		stockManagementService.voidStockItemPackagingUomReference(savedReference.getUuid(), "test void",
		    savedReference.getCreator().getUserId());
		Context.flushSession();
		Context.clearSession();
		
		StockItemPackagingUomReference voidedReference = stockManagementService
		        .getStockItemPackagingUomReferenceByUuid(savedReference.getUuid());
		assertNotNull(voidedReference);
		assertTrue(voidedReference.getVoided());
		assertEquals("test void", voidedReference.getVoidReason());
	}
	
	@Test
	public void voidStockItemPackagingUomReference_shouldBeANoOpWhenAlreadyVoided() {
		StockItemPackagingUomReference savedReference = createReferenceForServiceTests();
		
		stockManagementService.voidStockItemPackagingUomReference(savedReference.getUuid(), "test void",
		    savedReference.getCreator().getUserId());
		Context.flushSession();
		Context.clearSession();
		
		// a second void must not append the suffix again or replace the original void reason
		stockManagementService.voidStockItemPackagingUomReference(savedReference.getUuid(), "second void",
		    savedReference.getCreator().getUserId());
		Context.flushSession();
		Context.clearSession();
		
		StockItemPackagingUomReference voidedReference = stockManagementService
		        .getStockItemPackagingUomReferenceByUuid(savedReference.getUuid());
		assertTrue(voidedReference.getVoided());
		assertTrue(voidedReference.getStockReferenceCode().endsWith("(voided " + savedReference.getId() + ")")
		        && !voidedReference.getStockReferenceCode()
		                .endsWith("(voided " + savedReference.getId() + ") (voided " + savedReference.getId() + ")"));
		assertEquals("test void", voidedReference.getVoidReason());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldReuseACodeVoidedInTheSameTransaction() {
		StockItemPackagingUomReference reference = createReferenceForServiceTests();
		stockManagementService.voidStockItemPackagingUomReference(reference.getUuid(), "moved",
		    reference.getCreator().getUserId());
		
		StockItemPackagingUomReference replacement = new StockItemPackagingUomReference();
		replacement.setStockItemPackagingUOM(reference.getStockItemPackagingUOM());
		replacement.setReferenceSource(reference.getReferenceSource());
		replacement.setStockReferenceCode("M221680001EP30T");
		assertNotNull(stockManagementService.saveStockItemPackagingUomReference(replacement).getId());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldAllowRecreatingAfterVoid() {
		StockItemPackagingUomReference savedReference = createReferenceForServiceTests();
		
		stockManagementService.voidStockItemPackagingUomReference(savedReference.getUuid(), "test void",
		    savedReference.getCreator().getUserId());
		Context.flushSession();
		Context.clearSession();
		
		// voiding releases the source/code pair, so a replacement reference can reuse it
		StockItemPackagingUomReference replacement = new StockItemPackagingUomReference();
		replacement.setStockItemPackagingUOM(savedReference.getStockItemPackagingUOM());
		replacement.setReferenceSource(savedReference.getReferenceSource());
		replacement.setStockReferenceCode("M221680001EP30T");
		StockItemPackagingUomReference recreated = stockManagementService.saveStockItemPackagingUomReference(replacement);
		assertNotNull(recreated);
		assertNotNull(recreated.getUuid());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectDuplicateCodeWhenEditingAnExistingReference() {
		StockItemPackagingUomReference firstReference = createReferenceForServiceTests();
		
		StockItemPackagingUomReference secondReference = new StockItemPackagingUomReference();
		secondReference.setStockItemPackagingUOM(firstReference.getStockItemPackagingUOM());
		secondReference.setReferenceSource(firstReference.getReferenceSource());
		secondReference.setStockReferenceCode("OTHER-CODE");
		secondReference = stockManagementService.saveStockItemPackagingUomReference(secondReference);
		
		// the duplicate check must run without flushing the pending code edit, or the database
		// unique constraint rejects it before the service's "already exists" message is raised
		secondReference.setStockReferenceCode("M221680001EP30T");
		try {
			stockManagementService.saveStockItemPackagingUomReference(secondReference);
			fail("Expected an APIException to be thrown");
		}
		catch (APIException e) {
			assertThat(e.getMessage(), containsString("already exists"));
		}
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldUpdateAnExistingReference() {
		StockItemPackagingUomReference reference = createReferenceForServiceTests();
		reference.setName("renamed");
		stockManagementService.saveStockItemPackagingUomReference(reference);
		Context.flushSession();
		Context.clearSession();
		
		assertEquals("renamed",
		    stockManagementService.getStockItemPackagingUomReferenceByUuid(reference.getUuid()).getName());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectEditingAVoidedReference() {
		StockItemPackagingUomReference reference = createReferenceForServiceTests();
		
		stockManagementService.voidStockItemPackagingUomReference(reference.getUuid(), "test void",
		    reference.getCreator().getUserId());
		Context.flushSession();
		Context.clearSession();
		
		StockItemPackagingUomReference voidedReference = stockManagementService
		        .getStockItemPackagingUomReferenceByUuid(reference.getUuid());
		voidedReference.setStockReferenceCode("M221680001EP30T");
		try {
			stockManagementService.saveStockItemPackagingUomReference(voidedReference);
			fail("Expected an APIException to be thrown");
		}
		catch (APIException e) {
			assertThat(e.getMessage(), containsString("voided"));
		}
	}
	
	@Test
	public void saveUserRoleScope_shouldDefaultNullLocationAndOperationTypeLists() {
		stockManagementService.setDao(dao());
		UserRoleScopeDTO dto = new UserRoleScopeDTO();
		dto.setUserUuid(Context.getUserService().getUser(501).getUuid());
		dto.setRole("Provider");
		// locations and operation types deliberately left null: saving must not NPE
		UserRoleScope saved = stockManagementService.saveUserRoleScope(dto);
		assertNotNull(saved.getId());
		assertNotNull(saved.getRole());
		assertFalse(saved.getEnabled());
		assertFalse(saved.getPermanent());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectAReferenceCodeTooLongToVoid() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setVoided(false);
		dao().saveStockItemPackagingUOM(packagingUom);
		StockSource stockSource = createNonVoidedStockSource();
		
		// 235 characters is the longest code voiding can still suffix within VARCHAR(255)
		char[] longestVoidableCode = new char[235];
		Arrays.fill(longestVoidableCode, 'X');
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode(new String(longestVoidableCode));
		assertNotNull(stockManagementService.saveStockItemPackagingUomReference(reference).getId());
		
		// one character more and the (voided <id>) suffix would not fit
		char[] tooLongCode = new char[236];
		Arrays.fill(tooLongCode, 'X');
		StockItemPackagingUomReference tooLong = new StockItemPackagingUomReference();
		tooLong.setStockItemPackagingUOM(packagingUom);
		tooLong.setReferenceSource(stockSource);
		tooLong.setStockReferenceCode(new String(tooLongCode));
		try {
			stockManagementService.saveStockItemPackagingUomReference(tooLong);
			fail("Expected an APIException to be thrown");
		}
		catch (APIException e) {
			assertThat(e.getMessage(), containsString("too long"));
		}
	}
	
	@Test
	public void voidStockItemPackagingUomReference_shouldRejectALegacyCodeTooLongForTheSuffix() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setVoided(false);
		dao().saveStockItemPackagingUOM(packagingUom);
		StockSource stockSource = createNonVoidedStockSource();
		
		// a row saved before the save-side length guard existed: inserted through the dao, since
		// the service would no longer accept a code the (voided <id>) suffix cannot fit
		StockItemPackagingUomReference legacy = new StockItemPackagingUomReference();
		legacy.setStockItemPackagingUOM(packagingUom);
		legacy.setReferenceSource(stockSource);
		char[] legacyCode = new char[250];
		Arrays.fill(legacyCode, 'X');
		legacy.setStockReferenceCode(new String(legacyCode));
		StockItemPackagingUomReference saved = dao().saveStockItemPackagingUomReference(legacy);
		
		try {
			stockManagementService.voidStockItemPackagingUomReference(saved.getUuid(), "test void",
			    saved.getCreator().getUserId());
			fail("Expected an APIException to be thrown");
		}
		catch (APIException e) {
			assertThat(e.getMessage(), containsString("too long"));
		}
		
		// the failed void must not have left the managed entity half-voided (voided set, code
		// unsuffixed): re-reading after a flush shows the reference as it was
		Context.flushSession();
		Context.clearSession();
		StockItemPackagingUomReference untouched = stockManagementService
		        .getStockItemPackagingUomReferenceByUuid(saved.getUuid());
		assertFalse(untouched.getVoided());
		assertEquals(new String(legacyCode), untouched.getStockReferenceCode());
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectAPackagingUomVoidedInTheDatabase() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setVoided(false);
		dao().saveStockItemPackagingUOM(packagingUom);
		dao().voidStockItemPackagingUOM(packagingUom.getUuid(), "test void", Context.getAuthenticatedUser().getUserId());
		// the bulk-HQL void bypasses the session cache: clear it so the save path reads the row
		Context.flushSession();
		Context.clearSession();
		
		// a stale detached copy still claims non-voided: the guard must test the fetched row
		StockItemPackagingUOM staleCopy = new StockItemPackagingUOM();
		staleCopy.setId(packagingUom.getId());
		staleCopy.setUuid(packagingUom.getUuid());
		staleCopy.setVoided(false);
		
		StockSource stockSource = createNonVoidedStockSource();
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(staleCopy);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode("M221680001EP30T");
		try {
			stockManagementService.saveStockItemPackagingUomReference(reference);
			fail("Expected an APIException to be thrown");
		}
		catch (APIException e) {
			assertThat(e.getMessage(), containsString("voided stock item packaging UOM"));
		}
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectAStockSourceThatDoesNotExist() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setVoided(false);
		dao().saveStockItemPackagingUOM(packagingUom);
		
		// a fabricated source with a valid-looking id: the uuid existence check must catch it
		// before it dies at flush on the foreign key
		StockSource fabricated = new StockSource();
		fabricated.setId(999999);
		fabricated.setUuid("non-existent-source-uuid");
		
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setReferenceSource(fabricated);
		reference.setStockReferenceCode("M221680001EP30T");
		try {
			stockManagementService.saveStockItemPackagingUomReference(reference);
			fail("Expected an APIException to be thrown");
		}
		catch (APIException e) {
			assertThat(e.getMessage(), containsString("Stock source is required and must exist"));
		}
	}
	
	@Test
	public void getStockItemPackagingUomByReference_shouldNotResolveAReferenceOfAVoidedPackagingUom() {
		StockItemPackagingUomReference savedReference = createReferenceForServiceTests();
		dao().voidStockItemPackagingUOM(savedReference.getStockItemPackagingUOM().getUuid(), "test void",
		    savedReference.getCreator().getUserId());
		Context.flushSession();
		Context.clearSession();
		
		// the reference row stays active, but its packaging UOM is voided: resolving the code
		// must not hand back a voided packaging entity
		StockItemPackagingUOM resolved = stockManagementService
		        .getStockItemPackagingUomByReference(savedReference.getReferenceSource(), "M221680001EP30T");
		assertNull(resolved);
	}
	
	@Test
	public void saveStockItemPackagingUomReference_shouldRejectAVoidedStockSource() {
		stockManagementService.setDao(dao());
		StockItem stockItem = eu().newStockItem(dao(), false);
		dao().saveStockItem(stockItem);
		StockItemPackagingUOM packagingUom = eu().newStockItemPackagingUOM(dao(), false, stockItem);
		packagingUom.setVoided(false);
		dao().saveStockItemPackagingUOM(packagingUom);
		
		StockSource stockSource = createNonVoidedStockSource();
		stockSource.setVoided(true);
		stockSourceDAO.saveStockSource(stockSource);
		Context.flushSession();
		Context.clearSession();
		
		// the caller's copy still shows the source as active: the guard must test the fetched row
		stockSource.setVoided(false);
		StockItemPackagingUomReference reference = new StockItemPackagingUomReference();
		reference.setStockItemPackagingUOM(packagingUom);
		reference.setReferenceSource(stockSource);
		reference.setStockReferenceCode("M221680001EP30T");
		try {
			stockManagementService.saveStockItemPackagingUomReference(reference);
			fail("Expected an APIException to be thrown");
		}
		catch (APIException e) {
			assertThat(e.getMessage(), containsString("voided stock source"));
		}
	}
	
	@Test
	public void getStockItemPackagingUomByReference_shouldNotResolveAReferenceOfAVoidedSource() {
		StockItemPackagingUomReference savedReference = createReferenceForServiceTests();
		StockSource stockSource = savedReference.getReferenceSource();
		stockSource.setVoided(true);
		stockSourceDAO.saveStockSource(stockSource);
		Context.flushSession();
		Context.clearSession();
		
		// the source half of the dormancy filter: the reference row stays active, but resolving
		// its code must not hand back anything for a voided source
		StockItemPackagingUOM resolved = stockManagementService.getStockItemPackagingUomByReference(stockSource,
		    "M221680001EP30T");
		assertNull(resolved);
	}
	
	@Test
	public void getStockItemPackagingUomReferencesBySourceAndCode_shouldExcludeReferencesOfAVoidedPackagingUom() {
		StockItemPackagingUomReference savedReference = createReferenceForServiceTests();
		dao().voidStockItemPackagingUOM(savedReference.getStockItemPackagingUOM().getUuid(), "test void",
		    savedReference.getCreator().getUserId());
		Context.flushSession();
		Context.clearSession();
		
		// the REST search uses the same resolvable filter as the resolve, so a client is never
		// handed a stockItemPackagingUomUuid that stockitempackaginguom answers 404 for
		List<StockItemPackagingUomReference> references = stockManagementService
		        .getStockItemPackagingUomReferencesBySourceAndCode(savedReference.getReferenceSource().getUuid(),
		            "M221680001EP30T");
		assertNotNull(references);
		assertTrue(references.isEmpty());
	}
	
	@Test
	public void saveUserRoleScope_shouldNotThrow_whenLocationEnableDescendantsIsNull() {
		stockManagementService.setDao(dao());
		UserRoleScopeDTO dto = new UserRoleScopeDTO();
		dto.setUserUuid(Context.getUserService().getUser(501).getUuid());
		dto.setRole("Provider");
		UserRoleScopeLocationDTO locationDto = new UserRoleScopeLocationDTO();
		locationDto.setLocationUuid(Context.getLocationService().getLocation(1).getUuid());
		// enableDescendants deliberately left null: adding this location must not NPE
		dto.setLocations(new ArrayList<>(Arrays.asList(locationDto)));
		
		UserRoleScope saved = stockManagementService.saveUserRoleScope(dto);
		// the point of this test is that saving with a null enableDescendants does not throw; the
		// location rows are persisted separately from the in-memory scope collection
		assertNotNull(saved.getId());
	}
}

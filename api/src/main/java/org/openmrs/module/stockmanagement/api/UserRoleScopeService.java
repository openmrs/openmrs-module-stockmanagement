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

import java.util.HashSet;
import java.util.List;

import lombok.NonNull;
import org.openmrs.Location;
import org.openmrs.User;
import org.openmrs.annotation.Authorized;
import org.openmrs.api.OpenmrsService;
import org.openmrs.module.stockmanagement.api.dto.PrivilegeScope;
import org.openmrs.module.stockmanagement.api.dto.RecordPrivilegeFilter;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;

/**
 * Manages user role scopes and evaluates location- and operation-type-scoped stock permissions.
 */
public interface UserRoleScopeService extends OpenmrsService {
	
	/**
	 * @return the user role scope, or null when the id is null or matches none
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	UserRoleScope getUserRoleScope(Integer id);
	
	/**
	 * @return the user role scope, or null when the uuid is null, blank, or matches none
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	UserRoleScope getUserRoleScopeByUuid(String uuid);
	
	/**
	 * @return the matching user role scopes ordered newest first
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	List<UserRoleScope> getUserRoleScopes(@NonNull UserRoleScopeSearch search);
	
	/**
	 * @return the total number of user role scopes matching the search criteria
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	long getUserRoleScopeCount(@NonNull UserRoleScopeSearch search);
	
	/**
	 * Saves a user role scope after verifying the current user is not creating or modifying their own
	 * scope.
	 */
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE)
	UserRoleScope saveUserRoleScope(@NonNull UserRoleScope userRoleScope);
	
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE)
	UserRoleScope voidUserRoleScope(@NonNull UserRoleScope userRoleScope, String reason);
	
	/**
	 * Checks whether {@code user} holds {@code stockManagementPrivilege} for {@code location} and
	 * {@code stockOperationType}. Null {@code location} or {@code stockOperationType} acts as a
	 * wildcard for any location or operation type.
	 */
	@Authorized(value = { Privileges.APP_STOCKMANAGEMENT_DASHBOARD, Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE_QTY,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE, Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES,
	        Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_APPROVE,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_RECEIVEITEMS, Privileges.APP_STOCKMANAGEMENT_STOCKSOURCES,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKSOURCES_MUTATE, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONTYPE,
	        Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_REPORTS,
	        Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	boolean userHasStockManagementPrivilege(User user, Location location, StockOperationType stockOperationType,
	        String stockManagementPrivilege);
	
	/**
	 * @return flattened active privilege scopes granted to {@code user}, filtered by optional location,
	 *         operation type, and stock management privilege
	 */
	@Authorized(value = { Privileges.APP_STOCKMANAGEMENT_DASHBOARD, Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE_QTY,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE, Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES,
	        Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_APPROVE,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_RECEIVEITEMS, Privileges.APP_STOCKMANAGEMENT_STOCKSOURCES,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKSOURCES_MUTATE, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONTYPE,
	        Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_REPORTS,
	        Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	HashSet<PrivilegeScope> getPrivilegeScopes(User user, Location location, StockOperationType stockOperationType,
	        String stockManagementPrivilege);
	
	/**
	 * @return flattened active privilege scopes granted to {@code user}, filtered by optional location,
	 *         operation type, and stock management privilege list
	 */
	@Authorized(value = { Privileges.APP_STOCKMANAGEMENT_DASHBOARD, Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE_QTY,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE, Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES,
	        Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_APPROVE,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_RECEIVEITEMS, Privileges.APP_STOCKMANAGEMENT_STOCKSOURCES,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKSOURCES_MUTATE, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONTYPE,
	        Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_REPORTS,
	        Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	HashSet<PrivilegeScope> getPrivilegeScopes(User user, Location location, StockOperationType stockOperationType,
	        List<String> stockManagementPrivileges);
	
	/**
	 * @return location and operation-type pairs used to restrict record-level queries for {@code user}
	 */
	@Authorized(value = { Privileges.APP_STOCKMANAGEMENT_DASHBOARD, Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE, Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE_QTY,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_DISPENSE, Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES,
	        Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_APPROVE,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_RECEIVEITEMS, Privileges.APP_STOCKMANAGEMENT_STOCKSOURCES,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKSOURCES_MUTATE, Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONTYPE,
	        Privileges.TASK_STOCKMANAGEMENT_PARTY_READ, Privileges.APP_STOCKMANAGEMENT_REPORTS,
	        Privileges.TASK_STOCKMANAGEMENT_REPORTS_MUTATE }, requireAll = false)
	HashSet<RecordPrivilegeFilter> getRecordPrivilegeFilters(User user, Location location,
	        StockOperationType stockOperationType, String stockManagementPrivilege);
	
	/**
	 * @return distinct active user ids holding an active scope at the location (directly or via an
	 *         ancestor with descendants enabled) for any of the given role names
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	List<Integer> getActiveUsersAssignedForScope(@NonNull Integer locationId, @NonNull List<String> roles);
}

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
import org.openmrs.module.stockmanagement.api.dto.SessionInfo;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;

/**
 * Manages user role scopes and evaluates stock management access control checks.
 */
public interface UserRoleScopeService extends OpenmrsService {
	
	/**
	 * @return the user role scope, or null when the id is null or matches none
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	UserRoleScope getUserRoleScope(Integer id);
	
	/**
	 * @return the user role scope, or null when the uuid is null or matches none
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	UserRoleScope getUserRoleScopeByUuid(String uuid);
	
	/**
	 * @return the matching user role scopes
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	List<UserRoleScope> getUserRoleScopes(@NonNull UserRoleScopeSearch search);
	
	/**
	 * @return a page of matching user role scopes using a 0-based row offset and maximum row count
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	List<UserRoleScope> getUserRoleScopes(@NonNull UserRoleScopeSearch search, Integer firstResult, Integer maxResults);
	
	/**
	 * @return the total number of user role scopes matching the given search criteria
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	long countUserRoleScopes(@NonNull UserRoleScopeSearch search);
	
	/**
	 * Saves a user role scope and any cascaded location and operation type entries.
	 */
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE)
	UserRoleScope saveUserRoleScope(@NonNull UserRoleScope userRoleScope);
	
	/**
	 * Voids a user role scope and its child location and operation type entries.
	 */
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_USERROLESCOPES_MUTATE)
	UserRoleScope voidUserRoleScope(@NonNull UserRoleScope userRoleScope, String reason);
	
	/**
	 * @return user IDs of active users holding an enabled scope covering the given location and roles
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	List<Integer> getActiveUsersAssignedForScope(Integer locationId, List<String> roles);
	
	/**
	 * @return true if the specified user holds the given privilege scoped at the location and operation
	 *         type
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	boolean userHasStockManagementPrivilege(User user, Location location, StockOperationType stockOperationType,
	        String stockManagementPrivilege);
	
	/**
	 * @return the matching privilege scopes for the specified user
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	HashSet<PrivilegeScope> getPrivilegeScopes(User user, Location location, StockOperationType stockOperationType,
	        String stockManagementPrivilege);
	
	/**
	 * @return the matching privilege scopes for the specified user across any of the given privileges
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_USERROLESCOPES)
	HashSet<PrivilegeScope> getPrivilegeScopes(User user, Location location, StockOperationType stockOperationType,
	        List<String> stockManagementPrivileges);
	
	/**
	 * @return session privilege scopes for the currently authenticated user
	 */
	@Authorized()
	SessionInfo getCurrentUserSessionInfo();
	
	/**
	 * @return true if the currently authenticated user holds the given privilege scoped at the location
	 *         and operation type
	 */
	@Authorized()
	boolean currentUserHasStockManagementPrivilege(Location location, StockOperationType stockOperationType,
	        String stockManagementPrivilege);
	
	/**
	 * @return the matching privilege scopes for the currently authenticated user
	 */
	@Authorized()
	HashSet<PrivilegeScope> getCurrentUserPrivilegeScopes(Location location, StockOperationType stockOperationType,
	        String stockManagementPrivilege);
	
	/**
	 * @return the matching privilege scopes for the currently authenticated user across any of the
	 *         given privileges
	 */
	@Authorized()
	HashSet<PrivilegeScope> getCurrentUserPrivilegeScopes(Location location, StockOperationType stockOperationType,
	        List<String> stockManagementPrivileges);
	
	/**
	 * @return record-level location/operation filters for the currently authenticated user
	 */
	@Authorized()
	HashSet<RecordPrivilegeFilter> getCurrentUserRecordPrivilegeFilters(Location location,
	        StockOperationType stockOperationType, String stockManagementPrivilege);
}

/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.db;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lombok.NonNull;
import org.openmrs.Location;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.module.stockmanagement.api.dto.PrivilegeScope;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;

public interface UserRoleScopeDAO {
	
	/**
	 * @return the user role scope, or null when there is none with this id
	 */
	UserRoleScope getUserRoleScope(@NonNull Integer id);
	
	/**
	 * @return the user role scope, or null when there is none with this uuid
	 */
	UserRoleScope getUserRoleScopeByUuid(@NonNull String uuid);
	
	/**
	 * @return the matching user role scopes ordered newest first
	 */
	List<UserRoleScope> getUserRoleScopes(@NonNull UserRoleScopeSearch search);
	
	/**
	 * @return a page of matching user role scopes ordered newest first
	 */
	List<UserRoleScope> getUserRoleScopes(@NonNull UserRoleScopeSearch search, Integer firstResult, Integer maxResults);
	
	/**
	 * @return the total number of user role scopes matching the search criteria
	 */
	long getUserRoleScopeCount(@NonNull UserRoleScopeSearch search);
	
	UserRoleScope saveUserRoleScope(@NonNull UserRoleScope userRoleScope);
	
	/**
	 * Expands active, enabled user role scopes for a user and their effective roles into flattened
	 * privilege scope entries, resolving descendant locations where enabled.
	 */
	List<PrivilegeScope> getFlattenedUserRoleScopesByUser(User user, Set<Role> roles, Location location,
	        StockOperationType stockOperationType);
	
	/**
	 * @return distinct active user ids holding an active scope at the location (directly or via an
	 *         ancestor with descendants enabled) for any of the given role names
	 */
	List<Integer> getActiveUsersAssignedForScope(Integer locationId, List<String> roles);
	
	/**
	 * Resolves OpenMRS location ids keyed by location uuid without requiring location-list privileges.
	 */
	Map<String, Integer> getLocationIdsByUuids(Collection<String> locationUuids);
}

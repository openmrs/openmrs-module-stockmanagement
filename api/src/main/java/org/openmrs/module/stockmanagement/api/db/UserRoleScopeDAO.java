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

import org.openmrs.Location;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.module.stockmanagement.api.dto.PrivilegeScope;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;

public interface UserRoleScopeDAO {
	
	UserRoleScope getUserRoleScope(Integer id);
	
	UserRoleScope getUserRoleScopeByUuid(String uuid);
	
	List<UserRoleScope> getUserRoleScopes(UserRoleScopeSearch search);
	
	List<UserRoleScope> getUserRoleScopes(UserRoleScopeSearch search, Integer firstResult, Integer maxResults);
	
	long countUserRoleScopes(UserRoleScopeSearch search);
	
	UserRoleScope saveUserRoleScope(UserRoleScope userRoleScope);
	
	List<Integer> getActiveUsersAssignedForScope(Integer locationId, List<String> roles);
	
	List<PrivilegeScope> getFlattenedUserRoleScopesByUser(User user, Set<Role> roles, Location location,
	        StockOperationType stockOperationType);
	
	Map<String, Integer> getLocationIdsByUuid(Collection<String> uuids);
}

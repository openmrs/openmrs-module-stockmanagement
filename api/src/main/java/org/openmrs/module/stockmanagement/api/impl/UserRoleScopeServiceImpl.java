/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.openmrs.Location;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.api.context.Context;
import org.openmrs.api.impl.BaseOpenmrsService;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.StockManagementException;
import org.openmrs.module.stockmanagement.api.UserRoleScopeService;
import org.openmrs.module.stockmanagement.api.db.UserRoleScopeDAO;
import org.openmrs.module.stockmanagement.api.dto.PrivilegeScope;
import org.openmrs.module.stockmanagement.api.dto.RecordPrivilegeFilter;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@RequiredArgsConstructor
public class UserRoleScopeServiceImpl extends BaseOpenmrsService implements UserRoleScopeService {
	
	private final UserRoleScopeDAO dao;
	
	@Override
	@Transactional(readOnly = true)
	public UserRoleScope getUserRoleScope(Integer id) {
		return id == null ? null : dao.getUserRoleScope(id);
	}
	
	@Override
	@Transactional(readOnly = true)
	public UserRoleScope getUserRoleScopeByUuid(String uuid) {
		return StringUtils.isBlank(uuid) ? null : dao.getUserRoleScopeByUuid(uuid);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<UserRoleScope> getUserRoleScopes(@NonNull UserRoleScopeSearch search) {
		return dao.getUserRoleScopes(search);
	}
	
	@Override
	@Transactional(readOnly = true)
	public long getUserRoleScopeCount(@NonNull UserRoleScopeSearch search) {
		return dao.getUserRoleScopeCount(search);
	}
	
	@Override
	public UserRoleScope saveUserRoleScope(@NonNull UserRoleScope userRoleScope) {
		User authenticatedUser = Context.getAuthenticatedUser();
		if (!Boolean.TRUE.equals(userRoleScope.getVoided()) && userRoleScope.getUser() != null
		        && authenticatedUser != null) {
			boolean sameUser = authenticatedUser.equals(userRoleScope.getUser()) || (authenticatedUser.getUuid() != null
			        && authenticatedUser.getUuid().equalsIgnoreCase(userRoleScope.getUser().getUuid()));
			if (sameUser) {
				throw new StockManagementException(
				        Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.userUuid.selfupdate"));
			}
		}
		
		Date now = new Date();
		if (userRoleScope.getUserRoleScopeLocations() != null) {
			for (UserRoleScopeLocation scopeLocation : userRoleScope.getUserRoleScopeLocations()) {
				scopeLocation.setUserRoleScope(userRoleScope);
				if (Boolean.TRUE.equals(scopeLocation.getVoided())) {
					if (scopeLocation.getVoidedBy() == null) {
						scopeLocation.setVoidedBy(authenticatedUser);
					}
					if (scopeLocation.getDateVoided() == null) {
						scopeLocation.setDateVoided(now);
					}
				}
			}
		}
		if (userRoleScope.getUserRoleScopeOperationTypes() != null) {
			for (UserRoleScopeOperationType scopeOperationType : userRoleScope.getUserRoleScopeOperationTypes()) {
				scopeOperationType.setUserRoleScope(userRoleScope);
				if (Boolean.TRUE.equals(scopeOperationType.getVoided())) {
					if (scopeOperationType.getVoidedBy() == null) {
						scopeOperationType.setVoidedBy(authenticatedUser);
					}
					if (scopeOperationType.getDateVoided() == null) {
						scopeOperationType.setDateVoided(now);
					}
				}
			}
		}
		return dao.saveUserRoleScope(userRoleScope);
	}
	
	@Override
	public UserRoleScope voidUserRoleScope(@NonNull UserRoleScope userRoleScope, String reason) {
		return Context.getService(UserRoleScopeService.class).saveUserRoleScope(userRoleScope);
	}
	
	@Override
	@Transactional(readOnly = true)
	public boolean userHasStockManagementPrivilege(User user, Location location, StockOperationType stockOperationType,
	        String stockManagementPrivilege) {
		return !getPrivilegeScopes(user, location, stockOperationType, stockManagementPrivilege).isEmpty();
	}
	
	@Override
	@Transactional(readOnly = true)
	public HashSet<PrivilegeScope> getPrivilegeScopes(User user, Location location, StockOperationType stockOperationType,
	        String stockManagementPrivilege) {
		return getPrivilegeScopes(user, location, stockOperationType,
		    stockManagementPrivilege == null ? null : Collections.singletonList(stockManagementPrivilege));
	}
	
	@Override
	@Transactional(readOnly = true)
	public HashSet<PrivilegeScope> getPrivilegeScopes(User user, Location location, StockOperationType stockOperationType,
	        List<String> stockManagementPrivileges) {
		HashSet<PrivilegeScope> target = new HashSet<>();
		if (user == null) {
			return target;
		}
		Set<Role> allRoles = user.getAllRoles();
		if (allRoles == null || allRoles.isEmpty()) {
			return target;
		}
		List<PrivilegeScope> privilegeScopes = dao.getFlattenedUserRoleScopesByUser(user, allRoles, location,
		    stockOperationType);
		Map<String, List<PrivilegeScope>> roleGroups = privilegeScopes.stream()
		        .collect(Collectors.groupingBy(PrivilegeScope::getRole));
		for (Map.Entry<String, List<PrivilegeScope>> entry : roleGroups.entrySet()) {
			Optional<Role> role = allRoles.stream().filter(p -> p.getRole().equals(entry.getKey())).findFirst();
			if (!role.isPresent()) {
				continue;
			}
			List<String> allRolePrivileges = extractMatchingStockPrivileges(role.get(), stockManagementPrivileges);
			for (PrivilegeScope scope : entry.getValue()) {
				for (String privilege : allRolePrivileges) {
					PrivilegeScope newScope = scope.clone();
					newScope.setRole(null);
					newScope.setPrivilege(privilege);
					target.add(newScope);
				}
			}
		}
		return target;
	}
	
	@Override
	@Transactional(readOnly = true)
	public HashSet<RecordPrivilegeFilter> getRecordPrivilegeFilters(User user, Location location,
	        StockOperationType stockOperationType, String stockManagementPrivilege) {
		HashSet<RecordPrivilegeFilter> target = new HashSet<>();
		if (user == null) {
			return target;
		}
		Set<Role> allRoles = user.getAllRoles();
		if (allRoles == null || allRoles.isEmpty()) {
			return target;
		}
		List<String> requestedPrivileges = stockManagementPrivilege == null ? null
		        : Collections.singletonList(stockManagementPrivilege);
		List<PrivilegeScope> privilegeScopes = dao.getFlattenedUserRoleScopesByUser(user, allRoles, location,
		    stockOperationType);
		Map<String, List<PrivilegeScope>> roleGroups = privilegeScopes.stream()
		        .collect(Collectors.groupingBy(PrivilegeScope::getRole));
		
		List<PrivilegeScope> authorizedScopes = new ArrayList<>();
		Set<String> locationUuids = new LinkedHashSet<>();
		for (Map.Entry<String, List<PrivilegeScope>> entry : roleGroups.entrySet()) {
			Optional<Role> role = allRoles.stream().filter(p -> p.getRole().equals(entry.getKey())).findFirst();
			if (!role.isPresent() || extractMatchingStockPrivileges(role.get(), requestedPrivileges).isEmpty()) {
				continue;
			}
			for (PrivilegeScope scope : entry.getValue()) {
				authorizedScopes.add(scope);
				if (scope.getLocationUuid() != null) {
					locationUuids.add(scope.getLocationUuid());
				}
			}
		}
		if (authorizedScopes.isEmpty() || locationUuids.isEmpty()) {
			return target;
		}
		
		Map<String, Integer> locationIdsByUuid = dao.getLocationIdsByUuids(locationUuids);
		for (PrivilegeScope scope : authorizedScopes) {
			Integer locationId = locationIdsByUuid.get(scope.getLocationUuid());
			if (locationId == null) {
				continue;
			}
			RecordPrivilegeFilter recordPrivilegeFilter = new RecordPrivilegeFilter();
			recordPrivilegeFilter.setLocationId(locationId);
			recordPrivilegeFilter.setOperationType(scope.getStockOperationType());
			target.add(recordPrivilegeFilter);
		}
		return target;
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<Integer> getActiveUsersAssignedForScope(@NonNull Integer locationId, @NonNull List<String> roles) {
		return dao.getActiveUsersAssignedForScope(locationId, roles);
	}
	
	private List<String> extractMatchingStockPrivileges(Role role, Collection<String> requestedPrivileges) {
		Stream<Privilege> directPrivileges = role.getPrivileges() == null ? Stream.empty() : role.getPrivileges().stream();
		Stream<Privilege> inheritedPrivileges = role.getAllParentRoles() == null ? Stream.empty()
		        : role.getAllParentRoles().stream().filter(parent -> parent.getPrivileges() != null)
		                .flatMap(parent -> parent.getPrivileges().stream());
		return Stream.concat(directPrivileges, inheritedPrivileges).map(Privilege::getPrivilege)
		        .filter(p -> Privileges.ALL.contains(p) && (requestedPrivileges == null || requestedPrivileges.contains(p)))
		        .distinct().collect(Collectors.toList());
	}
}

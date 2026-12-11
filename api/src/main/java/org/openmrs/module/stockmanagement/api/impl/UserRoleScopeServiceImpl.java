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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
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
import org.openmrs.module.stockmanagement.api.dto.SessionInfo;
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
		return uuid == null ? null : dao.getUserRoleScopeByUuid(uuid);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<UserRoleScope> getUserRoleScopes(@NonNull UserRoleScopeSearch search) {
		return dao.getUserRoleScopes(search);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<UserRoleScope> getUserRoleScopes(@NonNull UserRoleScopeSearch search, Integer firstResult,
	        Integer maxResults) {
		return dao.getUserRoleScopes(search, firstResult, maxResults);
	}
	
	@Override
	@Transactional(readOnly = true)
	public long countUserRoleScopes(@NonNull UserRoleScopeSearch search) {
		return dao.countUserRoleScopes(search);
	}
	
	@Override
	public UserRoleScope saveUserRoleScope(@NonNull UserRoleScope userRoleScope) {
		if (!Boolean.TRUE.equals(userRoleScope.getVoided()) && isCurrentUser(userRoleScope.getUser())) {
			throw new StockManagementException(
			        Context.getMessageSourceService().getMessage("stockmanagement.userrolescopes.useruuid.selfupdate"));
		}
		if (userRoleScope.getUserRoleScopeLocations() != null) {
			for (UserRoleScopeLocation scopeLocation : userRoleScope.getUserRoleScopeLocations()) {
				if (scopeLocation.getUserRoleScope() == null) {
					scopeLocation.setUserRoleScope(userRoleScope);
				}
			}
		}
		if (userRoleScope.getUserRoleScopeOperationTypes() != null) {
			for (UserRoleScopeOperationType scopeOperationType : userRoleScope.getUserRoleScopeOperationTypes()) {
				if (scopeOperationType.getUserRoleScope() == null) {
					scopeOperationType.setUserRoleScope(userRoleScope);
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
	public List<Integer> getActiveUsersAssignedForScope(Integer locationId, List<String> roles) {
		return dao.getActiveUsersAssignedForScope(locationId, roles);
	}
	
	@Override
	@Transactional(readOnly = true)
	public boolean userHasStockManagementPrivilege(User user, Location location, StockOperationType stockOperationType,
	        String stockManagementPrivilege) {
		return !getPrivilegeScopesInternal(user, location, stockOperationType,
		    stockManagementPrivilege == null ? null : Collections.singletonList(stockManagementPrivilege)).isEmpty();
	}
	
	@Override
	@Transactional(readOnly = true)
	public HashSet<PrivilegeScope> getPrivilegeScopes(User user, Location location, StockOperationType stockOperationType,
	        String stockManagementPrivilege) {
		return getPrivilegeScopesInternal(user, location, stockOperationType,
		    stockManagementPrivilege == null ? null : Collections.singletonList(stockManagementPrivilege));
	}
	
	@Override
	@Transactional(readOnly = true)
	public HashSet<PrivilegeScope> getPrivilegeScopes(User user, Location location, StockOperationType stockOperationType,
	        List<String> stockManagementPrivileges) {
		return getPrivilegeScopesInternal(user, location, stockOperationType, stockManagementPrivileges);
	}
	
	@Override
	@Transactional(readOnly = true)
	public SessionInfo getCurrentUserSessionInfo() {
		SessionInfo sessionInfo = new SessionInfo();
		sessionInfo.setPrivileges(getPrivilegeScopesInternal(Context.getAuthenticatedUser(), null, null, null));
		return sessionInfo;
	}
	
	@Override
	@Transactional(readOnly = true)
	public boolean currentUserHasStockManagementPrivilege(Location location, StockOperationType stockOperationType,
	        String stockManagementPrivilege) {
		return !getPrivilegeScopesInternal(Context.getAuthenticatedUser(), location, stockOperationType,
		    stockManagementPrivilege == null ? null : Collections.singletonList(stockManagementPrivilege)).isEmpty();
	}
	
	@Override
	@Transactional(readOnly = true)
	public HashSet<PrivilegeScope> getCurrentUserPrivilegeScopes(Location location, StockOperationType stockOperationType,
	        String stockManagementPrivilege) {
		return getPrivilegeScopesInternal(Context.getAuthenticatedUser(), location, stockOperationType,
		    stockManagementPrivilege == null ? null : Collections.singletonList(stockManagementPrivilege));
	}
	
	@Override
	@Transactional(readOnly = true)
	public HashSet<PrivilegeScope> getCurrentUserPrivilegeScopes(Location location, StockOperationType stockOperationType,
	        List<String> stockManagementPrivileges) {
		return getPrivilegeScopesInternal(Context.getAuthenticatedUser(), location, stockOperationType,
		    stockManagementPrivileges);
	}
	
	@Override
	@Transactional(readOnly = true)
	public HashSet<RecordPrivilegeFilter> getCurrentUserRecordPrivilegeFilters(Location location,
	        StockOperationType stockOperationType, String stockManagementPrivilege) {
		HashSet<RecordPrivilegeFilter> target = new HashSet<>();
		User user = Context.getAuthenticatedUser();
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
		List<String> expectedPrivilege = stockManagementPrivilege == null ? null
		        : Collections.singletonList(stockManagementPrivilege);
		List<PrivilegeScope> matchingScopes = new ArrayList<>();
		for (Map.Entry<String, List<PrivilegeScope>> entry : roleGroups.entrySet()) {
			Optional<Role> role = findRole(allRoles, entry.getKey());
			if (!role.isPresent() || getMatchingPrivileges(role.get(), expectedPrivilege).isEmpty()) {
				continue;
			}
			matchingScopes.addAll(entry.getValue());
		}
		if (matchingScopes.isEmpty()) {
			return target;
		}
		Set<String> locationUuids = matchingScopes.stream().map(PrivilegeScope::getLocationUuid).filter(Objects::nonNull)
		        .collect(Collectors.toSet());
		Map<String, Integer> locationIdsByUuid = dao.getLocationIdsByUuid(locationUuids);
		for (PrivilegeScope scope : matchingScopes) {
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
	
	private HashSet<PrivilegeScope> getPrivilegeScopesInternal(User user, Location location,
	        StockOperationType stockOperationType, List<String> stockManagementPrivileges) {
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
			Optional<Role> role = findRole(allRoles, entry.getKey());
			if (!role.isPresent()) {
				continue;
			}
			List<String> allRolePrivileges = getMatchingPrivileges(role.get(), stockManagementPrivileges);
			for (PrivilegeScope scope : entry.getValue()) {
				for (String privilege : allRolePrivileges) {
					PrivilegeScope newScope = scope.clone();
					scope.setRole(null);
					newScope.setPrivilege(privilege);
					target.add(newScope);
				}
			}
		}
		return target;
	}
	
	private Optional<Role> findRole(Set<Role> roles, String roleName) {
		return roles.stream().filter(p -> p.getRole().equals(roleName)).findFirst();
	}
	
	private List<String> getMatchingPrivileges(Role role, List<String> stockManagementPrivileges) {
		Stream<Privilege> direct = role.getPrivileges() != null ? role.getPrivileges().stream() : Stream.empty();
		Stream<Privilege> inherited = role.getAllParentRoles() != null ? role.getAllParentRoles().stream()
		        .filter(p -> p.getPrivileges() != null).map(Role::getPrivileges).flatMap(Collection::stream)
		        : Stream.empty();
		return Stream.concat(direct, inherited).map(Privilege::getPrivilege).filter(
		    p -> stockManagementPrivileges == null || (stockManagementPrivileges.contains(p) && Privileges.ALL.contains(p)))
		        .distinct().collect(Collectors.toList());
	}
	
	private boolean isCurrentUser(User targetUser) {
		User authenticatedUser = Context.getAuthenticatedUser();
		if (authenticatedUser == null || targetUser == null) {
			return false;
		}
		if (authenticatedUser.getId() != null && targetUser.getId() != null) {
			return authenticatedUser.getId().equals(targetUser.getId());
		}
		return authenticatedUser.getUuid() != null && authenticatedUser.getUuid().equalsIgnoreCase(targetUser.getUuid());
	}
}

/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.db.hibernate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.Path;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.persistence.criteria.Subquery;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.hibernate.Hibernate;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.query.Query;
import org.openmrs.Location;
import org.openmrs.PersonName;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.module.stockmanagement.api.db.UserRoleScopeDAO;
import org.openmrs.module.stockmanagement.api.dto.PrivilegeScope;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;
import org.openmrs.module.stockmanagement.api.model.UserRoleScope;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeLocation;
import org.openmrs.module.stockmanagement.api.model.UserRoleScopeOperationType;
import org.openmrs.module.stockmanagement.api.search.UserRoleScopeSearch;
import org.openmrs.module.stockmanagement.api.utils.LocationHierarchyUtil;
import org.openmrs.util.OpenmrsUtil;

@RequiredArgsConstructor
public class HibernateUserRoleScopeDAO implements UserRoleScopeDAO {
	
	private final SessionFactory sessionFactory;
	
	@Override
	public UserRoleScope getUserRoleScope(@NonNull Integer id) {
		UserRoleScope scope = sessionFactory.getCurrentSession().get(UserRoleScope.class, id);
		initializeScope(scope);
		return scope;
	}
	
	@Override
	public UserRoleScope getUserRoleScopeByUuid(@NonNull String uuid) {
		UserRoleScope scope = sessionFactory.getCurrentSession()
		        .createQuery("from UserRoleScope where uuid = :uuid", UserRoleScope.class).setParameter("uuid", uuid)
		        .uniqueResult();
		initializeScope(scope);
		return scope;
	}
	
	@Override
	public List<UserRoleScope> getUserRoleScopes(@NonNull UserRoleScopeSearch search) {
		return getUserRoleScopes(search, null, null);
	}
	
	@Override
	public List<UserRoleScope> getUserRoleScopes(@NonNull UserRoleScopeSearch search, Integer firstResult,
	        Integer maxResults) {
		if (maxResults != null && maxResults <= 0) {
			return Collections.emptyList();
		}
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<UserRoleScope> query = cb.createQuery(UserRoleScope.class);
		Root<UserRoleScope> root = query.from(UserRoleScope.class);
		
		List<Predicate> predicates = buildPredicates(cb, query, root, search);
		query.where(predicates.toArray(new Predicate[0])).orderBy(cb.desc(root.get("dateCreated")), cb.desc(root.get("id")));
		
		Query<UserRoleScope> hibernateQuery = session.createQuery(query);
		if (firstResult != null && firstResult > 0) {
			hibernateQuery.setFirstResult(firstResult);
		}
		if (maxResults != null) {
			hibernateQuery.setMaxResults(maxResults);
		}
		
		List<UserRoleScope> scopes = hibernateQuery.getResultList();
		for (UserRoleScope scope : scopes) {
			initializeScope(scope);
		}
		return scopes;
	}
	
	@Override
	public long getUserRoleScopeCount(@NonNull UserRoleScopeSearch search) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<Long> query = cb.createQuery(Long.class);
		Root<UserRoleScope> root = query.from(UserRoleScope.class);
		
		List<Predicate> predicates = buildPredicates(cb, query, root, search);
		query.select(cb.count(root)).where(predicates.toArray(new Predicate[0]));
		Long count = session.createQuery(query).getSingleResult();
		return count == null ? 0L : count;
	}
	
	@Override
	public UserRoleScope saveUserRoleScope(@NonNull UserRoleScope userRoleScope) {
		sessionFactory.getCurrentSession().saveOrUpdate(userRoleScope);
		return userRoleScope;
	}
	
	@Override
	public List<PrivilegeScope> getFlattenedUserRoleScopesByUser(User user, Set<Role> roles, Location location,
	        StockOperationType stockOperationType) {
		if (user == null || roles == null || roles.isEmpty()) {
			return Collections.emptyList();
		}
		List<PrivilegeScope> result = getDescendantPrivilegeScopes(user, roles, location, stockOperationType);
		
		StringBuilder hql = new StringBuilder("SELECT DISTINCT urs.role.role, l.uuid, "
		        + "(SELECT p.uuid FROM stockmanagement.Party p WHERE p.location.id = l.id), "
		        + "ursot.stockOperationType, urs.permanent, urs.activeFrom, urs.activeTo "
		        + "FROM UserRoleScope urs JOIN urs.userRoleScopeLocations ursl "
		        + "JOIN urs.userRoleScopeOperationTypes ursot JOIN ursl.location l "
		        + "WHERE ursl.enableDescendants = false AND urs.user = :user AND urs.role IN (:roles) "
		        + "AND urs.enabled = true AND urs.voided = false "
		        + "AND (urs.permanent = true OR (urs.activeFrom <= :today AND urs.activeTo >= :today)) "
		        + "AND ursl.voided = false AND ursot.voided = false");
		
		if (location != null) {
			hql.append(" AND ursl.location = :location");
		}
		if (stockOperationType != null) {
			hql.append(" AND ursot.stockOperationType = :stockOperationType");
		}
		
		Query<Object[]> query = sessionFactory.getCurrentSession().createQuery(hql.toString(), Object[].class);
		Date today = OpenmrsUtil.firstSecondOfDay(new Date());
		query.setParameter("user", user);
		query.setParameterList("roles", roles);
		query.setParameter("today", today);
		if (location != null) {
			query.setParameter("location", location);
		}
		if (stockOperationType != null) {
			query.setParameter("stockOperationType", stockOperationType);
		}
		
		for (Object[] row : query.getResultList()) {
			result.add(toPrivilegeScope((String) row[0], (String) row[1], (String) row[2], (StockOperationType) row[3],
			    (Boolean) row[4], (Date) row[5], (Date) row[6]));
		}
		return result;
	}
	
	/**
	 * Expands the user's scopes that have descendants enabled into one {@link PrivilegeScope} per
	 * covered location. When {@code location} is given, a scope set on that location yields all of its
	 * descendants, while a scope set on an ancestor yields only {@code location} itself.
	 */
	private List<PrivilegeScope> getDescendantPrivilegeScopes(User user, Set<Role> roles, Location location,
	        StockOperationType stockOperationType) {
		StringBuilder hql = new StringBuilder("SELECT DISTINCT urs.role.role, ursl.location, "
		        + "ursot.stockOperationType, urs.permanent, urs.activeFrom, urs.activeTo "
		        + "FROM UserRoleScope urs JOIN urs.userRoleScopeLocations ursl "
		        + "JOIN urs.userRoleScopeOperationTypes ursot "
		        + "WHERE ursl.enableDescendants = true AND urs.user = :user AND urs.role IN (:roles) "
		        + "AND urs.enabled = true AND urs.voided = false "
		        + "AND (urs.permanent = true OR (urs.activeFrom <= :today AND urs.activeTo >= :today)) "
		        + "AND ursl.voided = false AND ursot.voided = false");
		if (stockOperationType != null) {
			hql.append(" AND ursot.stockOperationType = :stockOperationType");
		}
		
		Query<Object[]> query = sessionFactory.getCurrentSession().createQuery(hql.toString(), Object[].class);
		Date today = OpenmrsUtil.firstSecondOfDay(new Date());
		query.setParameter("user", user);
		query.setParameterList("roles", roles);
		query.setParameter("today", today);
		if (stockOperationType != null) {
			query.setParameter("stockOperationType", stockOperationType);
		}
		
		List<Object[]> scopeRows = query.getResultList();
		if (scopeRows.isEmpty()) {
			return new ArrayList<>();
		}
		
		List<Integer> locationAncestorIds = location == null ? null : LocationHierarchyUtil.getSelfAndAncestorIds(location);
		Map<Location, List<Integer>> coveredLocationIds = new HashMap<>();
		for (Object[] row : scopeRows) {
			coveredLocationIds.computeIfAbsent((Location) row[1], scopeLocation -> {
				if (location == null || scopeLocation.equals(location)) {
					return LocationHierarchyUtil.getSelfAndDescendantIds(scopeLocation);
				}
				return locationAncestorIds.contains(scopeLocation.getLocationId())
				        ? Collections.singletonList(location.getLocationId())
				        : Collections.emptyList();
			});
		}
		
		Set<Integer> allLocationIds = coveredLocationIds.values().stream().flatMap(List::stream).collect(Collectors.toSet());
		Map<Integer, List<String[]>> uuidsByLocationId = new HashMap<>();
		if (!allLocationIds.isEmpty()) {
			// a location that has not been used for stock yet has no party, and the scope still covers it
			Query<Object[]> locationQuery = sessionFactory.getCurrentSession()
			        .createQuery("SELECT l.locationId, l.uuid, "
			                + "(SELECT p.uuid FROM stockmanagement.Party p WHERE p.location.id = l.locationId) "
			                + "FROM Location l WHERE l.locationId IN (:ids)",
			            Object[].class);
			locationQuery.setParameterList("ids", allLocationIds);
			for (Object[] row : locationQuery.getResultList()) {
				uuidsByLocationId.computeIfAbsent((Integer) row[0], id -> new ArrayList<>())
				        .add(new String[] { (String) row[1], (String) row[2] });
			}
		}
		
		Set<PrivilegeScope> result = new LinkedHashSet<>();
		for (Object[] row : scopeRows) {
			for (Integer locationId : coveredLocationIds.get((Location) row[1])) {
				for (String[] uuids : uuidsByLocationId.getOrDefault(locationId, Collections.emptyList())) {
					result.add(toPrivilegeScope((String) row[0], uuids[0], uuids[1], (StockOperationType) row[2],
					    (Boolean) row[3], (Date) row[4], (Date) row[5]));
				}
			}
		}
		return new ArrayList<>(result);
	}
	
	@Override
	public List<Integer> getActiveUsersAssignedForScope(Integer locationId, List<String> roles) {
		if (locationId == null || roles == null || roles.isEmpty()) {
			return Collections.emptyList();
		}
		Session session = sessionFactory.getCurrentSession();
		Location location = session.get(Location.class, locationId);
		if (location == null) {
			return Collections.emptyList();
		}
		
		Date today = OpenmrsUtil.firstSecondOfDay(new Date());
		Set<Integer> userIds = new LinkedHashSet<>();
		
		// a scope with descendants enabled covers the location if it is set on the location or any ancestor
		Query<Integer> ancestorQuery = session.createQuery(
		    "SELECT DISTINCT urs.user.userId " + "FROM UserRoleScope urs JOIN urs.userRoleScopeLocations ursl "
		            + "JOIN urs.user u, Location l " + "WHERE urs.role.role IN (:roles) AND ursl.enableDescendants = true "
		            + "AND ursl.location.id IN (:ancestorIds) AND l.id = :locid "
		            + "AND urs.enabled = true AND urs.voided = false "
		            + "AND (urs.permanent = true OR (urs.activeFrom <= :today AND urs.activeTo >= :today)) "
		            + "AND ursl.voided = false AND u.retired = false AND l.retired = false",
		    Integer.class);
		ancestorQuery.setParameter("locid", locationId);
		ancestorQuery.setParameterList("ancestorIds", LocationHierarchyUtil.getSelfAndAncestorIds(location));
		ancestorQuery.setParameterList("roles", roles);
		ancestorQuery.setParameter("today", today);
		userIds.addAll(ancestorQuery.getResultList());
		
		Query<Integer> directQuery = session.createQuery(
		    "SELECT DISTINCT urs.user.userId " + "FROM UserRoleScope urs JOIN urs.userRoleScopeLocations ursl "
		            + "JOIN urs.user u JOIN ursl.location l " + "WHERE urs.role.role IN (:roles) AND l.locationId = :locid "
		            + "AND ursl.enableDescendants = false AND urs.enabled = true AND urs.voided = false "
		            + "AND (urs.permanent = true OR (urs.activeFrom <= :today AND urs.activeTo >= :today)) "
		            + "AND ursl.voided = false AND u.retired = false AND l.retired = false",
		    Integer.class);
		directQuery.setParameter("locid", locationId);
		directQuery.setParameterList("roles", roles);
		directQuery.setParameter("today", today);
		userIds.addAll(directQuery.getResultList());
		
		return new ArrayList<>(userIds);
	}
	
	@Override
	public Map<String, Integer> getLocationIdsByUuids(Collection<String> locationUuids) {
		if (locationUuids == null || locationUuids.isEmpty()) {
			return Collections.emptyMap();
		}
		List<Object[]> rows = sessionFactory.getCurrentSession()
		        .createQuery("SELECT l.uuid, l.locationId FROM Location l WHERE l.uuid IN (:uuids)", Object[].class)
		        .setParameterList("uuids", locationUuids).getResultList();
		Map<String, Integer> idsByUuid = new HashMap<>();
		for (Object[] row : rows) {
			idsByUuid.put((String) row[0], (Integer) row[1]);
		}
		return idsByUuid;
	}
	
	private List<Predicate> buildPredicates(CriteriaBuilder cb, CriteriaQuery<?> query, Root<UserRoleScope> root,
	        UserRoleScopeSearch search) {
		List<Predicate> predicates = new ArrayList<>();
		if (!search.getIncludeVoided()) {
			predicates.add(cb.isFalse(root.get("voided")));
		}
		if (search.getUser() != null) {
			predicates.add(cb.equal(root.get("user"), search.getUser()));
		}
		if (search.getRole() != null) {
			predicates.add(cb.equal(root.get("role"), search.getRole()));
		}
		if (search.getEnabled() != null) {
			predicates.add(cb.equal(root.get("enabled"), search.getEnabled()));
		}
		if (StringUtils.isNotBlank(search.getQuery())) {
			Join<UserRoleScope, User> userJoin = root.join("user");
			String normalized = search.getQuery().replace(", ", " ").trim();
			for (String rawToken : normalized.split("\\s+")) {
				if (rawToken.isEmpty()) {
					continue;
				}
				String prefix = rawToken.toLowerCase().replaceAll("[!%_]", "!$0") + "%";
				
				Subquery<Integer> nameSubquery = query.subquery(Integer.class);
				Root<PersonName> pn = nameSubquery.from(PersonName.class);
				nameSubquery.select(cb.literal(1)).where(cb.equal(pn.get("person"), userJoin.get("person")),
				    cb.isFalse(pn.get("voided")),
				    cb.or(cb.like(cb.lower(pn.get("givenName")), prefix, '!'),
				        cb.like(cb.lower(pn.get("middleName")), prefix, '!'),
				        cb.like(cb.lower(pn.get("familyName")), prefix, '!'),
				        cb.like(cb.lower(pn.get("familyName2")), prefix, '!')));
				
				predicates.add(cb.or(cb.like(cb.lower(userJoin.get("username")), prefix, '!'),
				    cb.like(cb.lower(userJoin.get("systemId")), prefix, '!'), cb.exists(nameSubquery)));
			}
		}
		if (search.getLocation() != null) {
			Subquery<Integer> locationSubquery = query.subquery(Integer.class);
			Root<UserRoleScopeLocation> locRoot = locationSubquery.from(UserRoleScopeLocation.class);
			Path<UserRoleScope> parentRef = locRoot.get("userRoleScope");
			locationSubquery.select(locRoot.get("id")).where(cb.equal(parentRef, root), cb.isFalse(locRoot.get("voided")),
			    cb.equal(locRoot.get("location"), search.getLocation()));
			predicates.add(cb.exists(locationSubquery));
		}
		if (search.getOperationType() != null) {
			Subquery<Integer> opTypeSubquery = query.subquery(Integer.class);
			Root<UserRoleScopeOperationType> opRoot = opTypeSubquery.from(UserRoleScopeOperationType.class);
			Path<UserRoleScope> parentRef = opRoot.get("userRoleScope");
			opTypeSubquery.select(opRoot.get("id")).where(cb.equal(parentRef, root), cb.isFalse(opRoot.get("voided")),
			    cb.equal(opRoot.get("stockOperationType"), search.getOperationType()));
			predicates.add(cb.exists(opTypeSubquery));
		}
		return predicates;
	}
	
	private static PrivilegeScope toPrivilegeScope(String role, String locationUuid, String partyUuid,
	        StockOperationType stockOperationType, Boolean permanent, Date activeFrom, Date activeTo) {
		PrivilegeScope scope = new PrivilegeScope();
		scope.setRole(role);
		scope.setLocationUuid(locationUuid);
		scope.setPartyUuid(partyUuid);
		scope.setStockOperationType(stockOperationType);
		scope.setIsPermanent(Boolean.TRUE.equals(permanent));
		scope.setActiveFrom(activeFrom);
		scope.setActiveTo(activeTo);
		return scope;
	}
	
	private static void initializeScope(UserRoleScope scope) {
		if (scope == null) {
			return;
		}
		Hibernate.initialize(scope.getUser());
		Hibernate.initialize(scope.getRole());
		if (scope.getUserRoleScopeLocations() != null) {
			Hibernate.initialize(scope.getUserRoleScopeLocations());
			for (UserRoleScopeLocation loc : scope.getUserRoleScopeLocations()) {
				Hibernate.initialize(loc.getLocation());
			}
		}
		if (scope.getUserRoleScopeOperationTypes() != null) {
			Hibernate.initialize(scope.getUserRoleScopeOperationTypes());
		}
	}
}

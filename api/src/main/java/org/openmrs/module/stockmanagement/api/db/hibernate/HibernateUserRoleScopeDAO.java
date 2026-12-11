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
import javax.persistence.criteria.AbstractQuery;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.persistence.criteria.Subquery;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.query.Query;
import org.hibernate.transform.AliasToBeanResultTransformer;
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
		return sessionFactory.getCurrentSession().get(UserRoleScope.class, id);
	}
	
	@Override
	public UserRoleScope getUserRoleScopeByUuid(@NonNull String uuid) {
		return sessionFactory.getCurrentSession().createQuery("from UserRoleScope where uuid = :uuid", UserRoleScope.class)
		        .setParameter("uuid", uuid).uniqueResult();
	}
	
	@Override
	public List<UserRoleScope> getUserRoleScopes(@NonNull UserRoleScopeSearch search) {
		return getUserRoleScopes(search, null, null);
	}
	
	@Override
	public List<UserRoleScope> getUserRoleScopes(@NonNull UserRoleScopeSearch search, Integer firstResult,
	        Integer maxResults) {
		if (maxResults != null && maxResults <= 0) {
			return new ArrayList<>();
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
		return hibernateQuery.getResultList();
	}
	
	@Override
	public long countUserRoleScopes(@NonNull UserRoleScopeSearch search) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<Long> query = cb.createQuery(Long.class);
		Root<UserRoleScope> root = query.from(UserRoleScope.class);
		
		List<Predicate> predicates = buildPredicates(cb, query, root, search);
		query.select(cb.count(root)).where(predicates.toArray(new Predicate[0]));
		Long count = session.createQuery(query).getSingleResult();
		return count == null ? 0L : count;
	}
	
	private List<Predicate> buildPredicates(CriteriaBuilder cb, AbstractQuery<?> query, Root<UserRoleScope> root,
	        UserRoleScopeSearch search) {
		List<Predicate> predicates = new ArrayList<>();
		if (StringUtils.isNotBlank(search.getQuery())) {
			Join<UserRoleScope, User> userJoin = root.join("user");
			String normalizedQuery = search.getQuery().replace(", ", " ").trim();
			if (StringUtils.isNotBlank(normalizedQuery)) {
				for (String token : normalizedQuery.split("\\s+")) {
					String prefix = token.toLowerCase().replaceAll("[!%_]", "!$0") + "%";
					Subquery<Integer> pnSub = query.subquery(Integer.class);
					Root<PersonName> pn = pnSub.from(PersonName.class);
					pnSub.select(cb.literal(1)).where(cb.equal(pn.get("person"), userJoin.get("person")),
					    cb.isFalse(pn.get("voided")),
					    cb.or(cb.like(cb.lower(pn.get("givenName")), prefix, '!'),
					        cb.like(cb.lower(pn.get("middleName")), prefix, '!'),
					        cb.like(cb.lower(pn.get("familyName")), prefix, '!'),
					        cb.like(cb.lower(pn.get("familyName2")), prefix, '!')));
					predicates.add(cb.or(cb.like(cb.lower(userJoin.get("username")), prefix, '!'),
					    cb.like(cb.lower(userJoin.get("systemId")), prefix, '!'), cb.exists(pnSub)));
				}
			}
		}
		if (search.getUser() != null) {
			predicates.add(cb.equal(root.get("user"), search.getUser()));
		}
		if (search.getRole() != null) {
			predicates.add(cb.equal(root.get("role"), search.getRole()));
		}
		if (search.getLocation() != null) {
			Subquery<Integer> locationSub = query.subquery(Integer.class);
			Root<UserRoleScopeLocation> locRoot = locationSub.from(UserRoleScopeLocation.class);
			locationSub.select(cb.literal(1)).where(cb.equal(locRoot.get("userRoleScope"), root),
			    cb.isFalse(locRoot.get("voided")), cb.equal(locRoot.get("location"), search.getLocation()));
			predicates.add(cb.exists(locationSub));
		}
		if (search.getOperationType() != null) {
			Subquery<Integer> opSub = query.subquery(Integer.class);
			Root<UserRoleScopeOperationType> opRoot = opSub.from(UserRoleScopeOperationType.class);
			opSub.select(cb.literal(1)).where(cb.equal(opRoot.get("userRoleScope"), root), cb.isFalse(opRoot.get("voided")),
			    cb.equal(opRoot.get("stockOperationType"), search.getOperationType()));
			predicates.add(cb.exists(opSub));
		}
		if (search.getEnabled() != null) {
			predicates.add(cb.equal(root.get("enabled"), search.getEnabled()));
		}
		if (!search.getIncludeVoided()) {
			predicates.add(cb.isFalse(root.get("voided")));
		}
		return predicates;
	}
	
	@Override
	public UserRoleScope saveUserRoleScope(@NonNull UserRoleScope userRoleScope) {
		sessionFactory.getCurrentSession().saveOrUpdate(userRoleScope);
		return userRoleScope;
	}
	
	@Override
	public List<Integer> getActiveUsersAssignedForScope(Integer locationId, List<String> roles) {
		if (locationId == null || roles == null || roles.isEmpty()) {
			return new ArrayList<>();
		}
		Session session = sessionFactory.getCurrentSession();
		Location location = session.get(Location.class, locationId);
		if (location == null) {
			return new ArrayList<>();
		}
		Date today = OpenmrsUtil.firstSecondOfDay(new Date());
		Set<Integer> result = new LinkedHashSet<>();
		
		// a scope with descendants enabled covers the location if it is set on the location or any ancestor
		List<Integer> descendantUserIds = session
		        .createQuery("SELECT DISTINCT urs.user.userId FROM UserRoleScope urs "
		                + "JOIN urs.userRoleScopeLocations ursl JOIN urs.user u, Location l "
		                + "WHERE urs.role.role in (:roles) AND ursl.enableDescendants = 1 "
		                + "AND ursl.location.id in (:ancestorIds) AND l.id = :locid "
		                + "AND urs.enabled = 1 AND urs.voided = 0 "
		                + "AND (urs.permanent = 1 OR (urs.activeFrom <= :from AND urs.activeTo >= :to)) "
		                + "AND ursl.voided = 0 AND u.retired = 0 AND l.retired = 0",
		            Integer.class)
		        .setParameter("locid", locationId)
		        .setParameterList("ancestorIds", LocationHierarchyUtil.getSelfAndAncestorIds(location))
		        .setParameterList("roles", roles).setParameter("from", today).setParameter("to", today).getResultList();
		result.addAll(descendantUserIds);
		
		List<Integer> directUserIds = session
		        .createQuery("SELECT DISTINCT urs.user.userId FROM UserRoleScope urs "
		                + "JOIN urs.userRoleScopeLocations ursl JOIN urs.user u JOIN ursl.location l "
		                + "WHERE urs.role.role in (:roles) AND l.locationId = :locid "
		                + "AND ursl.enableDescendants = 0 AND urs.enabled = 1 AND urs.voided = 0 "
		                + "AND (urs.permanent = 1 OR (urs.activeFrom <= :from AND urs.activeTo >= :to)) "
		                + "AND ursl.voided = 0 AND u.retired = 0 AND l.retired = 0",
		            Integer.class)
		        .setParameter("locid", locationId).setParameterList("roles", roles).setParameter("from", today)
		        .setParameter("to", today).getResultList();
		result.addAll(directUserIds);
		
		return new ArrayList<>(result);
	}
	
	@Override
	@SuppressWarnings({ "deprecation", "unchecked" })
	public List<PrivilegeScope> getFlattenedUserRoleScopesByUser(User user, Set<Role> roles, Location location,
	        StockOperationType stockOperationType) {
		if (user == null || roles == null || roles.isEmpty()) {
			return new ArrayList<>();
		}
		List<PrivilegeScope> result = getDescendantPrivilegeScopes(user, roles, location, stockOperationType);
		
		StringBuilder hqlQuery = new StringBuilder("SELECT DISTINCT urs.role.role as role, l.uuid as locationUuid,"
		        + " (SELECT p.uuid FROM stockmanagement.Party p WHERE p.location.id = l.id) as partyUuid,"
		        + " ursot.stockOperationType as stockOperationType, urs.permanent as isPermanent,"
		        + " urs.activeFrom as activeFrom, urs.activeTo as activeTo"
		        + " FROM UserRoleScope urs JOIN urs.userRoleScopeLocations ursl"
		        + " JOIN urs.userRoleScopeOperationTypes ursot, Location l"
		        + " WHERE ursl.enableDescendants = 0 AND ursl.location.id = l.id"
		        + " AND urs.user = :user AND urs.role in (:roles) AND urs.enabled = 1 AND urs.voided = 0"
		        + " AND (urs.permanent = 1 OR (urs.activeFrom <= :from AND urs.activeTo >= :to))"
		        + " AND ursl.voided = 0 AND ursot.voided = 0");
		
		Map<String, Object> parameterList = new HashMap<>();
		if (location != null) {
			hqlQuery.append(" AND ursl.location = :location");
			parameterList.put("location", location);
		}
		if (stockOperationType != null) {
			hqlQuery.append(" AND ursot.stockOperationType = :stockOperationType");
			parameterList.put("stockOperationType", stockOperationType);
		}
		
		Date today = OpenmrsUtil.firstSecondOfDay(new Date());
		Query<?> query = sessionFactory.getCurrentSession().createQuery(hqlQuery.toString());
		query.setParameter("user", user);
		query.setParameterList("roles", roles);
		query.setParameter("from", today);
		query.setParameter("to", today);
		for (Map.Entry<String, Object> entry : parameterList.entrySet()) {
			query.setParameter(entry.getKey(), entry.getValue());
		}
		query.setResultTransformer(new AliasToBeanResultTransformer(PrivilegeScope.class));
		result.addAll((List<PrivilegeScope>) query.list());
		return result;
	}
	
	/**
	 * Expands the user's scopes that have descendants enabled into one {@link PrivilegeScope} per
	 * location at the scope location or any of its descendants. When {@code location} is given, a scope
	 * set on that location yields all of its descendants, while a scope set on an ancestor yields only
	 * {@code location} itself.
	 */
	private List<PrivilegeScope> getDescendantPrivilegeScopes(User user, Set<Role> roles, Location location,
	        StockOperationType stockOperationType) {
		StringBuilder hqlQuery = new StringBuilder("SELECT DISTINCT urs.role.role, ursl.location,"
		        + " ursot.stockOperationType, urs.permanent, urs.activeFrom, urs.activeTo"
		        + " FROM UserRoleScope urs JOIN urs.userRoleScopeLocations ursl"
		        + " JOIN urs.userRoleScopeOperationTypes ursot"
		        + " WHERE ursl.enableDescendants = 1 AND urs.user = :user AND urs.role in (:roles)"
		        + " AND urs.enabled = 1 AND urs.voided = 0"
		        + " AND (urs.permanent = 1 OR (urs.activeFrom <= :from AND urs.activeTo >= :to))"
		        + " AND ursl.voided = 0 AND ursot.voided = 0");
		if (stockOperationType != null) {
			hqlQuery.append(" AND ursot.stockOperationType = :stockOperationType");
		}
		
		Session session = sessionFactory.getCurrentSession();
		Date today = OpenmrsUtil.firstSecondOfDay(new Date());
		Query<Object[]> query = session.createQuery(hqlQuery.toString(), Object[].class);
		query.setParameter("user", user);
		query.setParameterList("roles", roles);
		query.setParameter("from", today);
		query.setParameter("to", today);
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
			List<Object[]> locationRows = session
			        .createQuery("SELECT l.locationId, l.uuid,"
			                + " (SELECT p.uuid FROM stockmanagement.Party p WHERE p.location.id = l.locationId)"
			                + " FROM Location l WHERE l.locationId in (:ids)",
			            Object[].class)
			        .setParameterList("ids", allLocationIds).getResultList();
			for (Object[] row : locationRows) {
				uuidsByLocationId.computeIfAbsent((Integer) row[0], id -> new ArrayList<>())
				        .add(new String[] { (String) row[1], (String) row[2] });
			}
		}
		
		Set<PrivilegeScope> result = new LinkedHashSet<>();
		for (Object[] row : scopeRows) {
			for (Integer locationId : coveredLocationIds.get((Location) row[1])) {
				for (String[] uuids : uuidsByLocationId.getOrDefault(locationId, Collections.emptyList())) {
					PrivilegeScope privilegeScope = new PrivilegeScope();
					privilegeScope.setRole((String) row[0]);
					privilegeScope.setLocationUuid(uuids[0]);
					privilegeScope.setPartyUuid(uuids[1]);
					privilegeScope.setStockOperationType((StockOperationType) row[2]);
					privilegeScope.setIsPermanent(Boolean.TRUE.equals(row[3]));
					privilegeScope.setActiveFrom((Date) row[4]);
					privilegeScope.setActiveTo((Date) row[5]);
					result.add(privilegeScope);
				}
			}
		}
		return new ArrayList<>(result);
	}
	
	@Override
	public Map<String, Integer> getLocationIdsByUuid(Collection<String> uuids) {
		if (uuids == null || uuids.isEmpty()) {
			return Collections.emptyMap();
		}
		List<Object[]> rows = sessionFactory.getCurrentSession()
		        .createQuery("SELECT l.uuid, l.locationId FROM Location l WHERE l.uuid IN (:uuids)", Object[].class)
		        .setParameterList("uuids", uuids).getResultList();
		Map<String, Integer> result = new HashMap<>();
		for (Object[] row : rows) {
			result.put((String) row[0], (Integer) row[1]);
		}
		return result;
	}
}

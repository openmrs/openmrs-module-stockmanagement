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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.persistence.criteria.Subquery;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.query.Query;
import org.openmrs.Location;
import org.openmrs.LocationTag;
import org.openmrs.module.stockmanagement.api.db.PartyDAO;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.PartySearch;

@RequiredArgsConstructor
public class HibernatePartyDAO implements PartyDAO {
	
	private final SessionFactory sessionFactory;
	
	@Override
	public Party getParty(@NonNull Integer id) {
		return sessionFactory.getCurrentSession()
		        .createQuery("select p from stockmanagement.Party p left join fetch p.location left join fetch p.stockSource"
		                + " where p.id = :id",
		            Party.class)
		        .setParameter("id", id).uniqueResult();
	}
	
	@Override
	public Party getPartyByUuid(@NonNull String uuid) {
		return sessionFactory.getCurrentSession()
		        .createQuery("select p from stockmanagement.Party p left join fetch p.location left join fetch p.stockSource"
		                + " where p.uuid = :uuid",
		            Party.class)
		        .setParameter("uuid", uuid).uniqueResult();
	}
	
	@Override
	public Party getPartyByLocation(@NonNull Location location) {
		return sessionFactory.getCurrentSession()
		        .createQuery("select p from stockmanagement.Party p left join fetch p.location left join fetch p.stockSource"
		                + " where p.location = :location",
		            Party.class)
		        .setParameter("location", location).uniqueResult();
	}
	
	@Override
	public Party getPartyByStockSource(@NonNull StockSource stockSource) {
		return sessionFactory.getCurrentSession()
		        .createQuery("select p from stockmanagement.Party p left join fetch p.location left join fetch p.stockSource"
		                + " where p.stockSource = :stockSource",
		            Party.class)
		        .setParameter("stockSource", stockSource).uniqueResult();
	}
	
	@Override
	@SuppressWarnings("unchecked")
	public List<Party> getParties(@NonNull PartySearch search) {
		if (hasEmptyFilter(search)) {
			return Collections.emptyList();
		}
		if (search.getLimit() != null && search.getLimit() <= 0) {
			return Collections.emptyList();
		}
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<Party> query = cb.createQuery(Party.class);
		Root<Party> root = query.from(Party.class);
		// Hibernate's fetch join node also implements Join, reusing it avoids a duplicate SQL join.
		Join<Party, Location> locationJoin = (Join<Party, Location>) (Object) root.fetch("location", JoinType.LEFT);
		Join<Party, StockSource> stockSourceJoin = (Join<Party, StockSource>) (Object) root.fetch("stockSource",
		    JoinType.LEFT);
		
		List<Predicate> predicates = buildPredicates(cb, query, root, locationJoin, stockSourceJoin, search);
		if (!predicates.isEmpty()) {
			query.where(predicates.toArray(new Predicate[0]));
		}
		
		Expression<String> partyName = cb.coalesce(locationJoin.get("name"), stockSourceJoin.get("name"));
		query.orderBy(cb.asc(cb.lower(partyName)), cb.asc(root.get("id")));
		
		Query<Party> hibernateQuery = session.createQuery(query);
		if (search.getStartIndex() != null && search.getStartIndex() > 0) {
			hibernateQuery.setFirstResult(search.getStartIndex());
		}
		if (search.getLimit() != null) {
			hibernateQuery.setMaxResults(search.getLimit());
		}
		return hibernateQuery.getResultList();
	}
	
	@Override
	public long getPartyCount(@NonNull PartySearch search) {
		if (hasEmptyFilter(search)) {
			return 0L;
		}
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<Long> query = cb.createQuery(Long.class);
		Root<Party> root = query.from(Party.class);
		Join<Party, Location> locationJoin = root.join("location", JoinType.LEFT);
		Join<Party, StockSource> stockSourceJoin = root.join("stockSource", JoinType.LEFT);
		
		List<Predicate> predicates = buildPredicates(cb, query, root, locationJoin, stockSourceJoin, search);
		query.select(cb.count(root));
		if (!predicates.isEmpty()) {
			query.where(predicates.toArray(new Predicate[0]));
		}
		Long count = session.createQuery(query).uniqueResult();
		return count != null ? count : 0L;
	}
	
	@Override
	public List<Party> getAllPartiesWithLocationTags() {
		Session session = sessionFactory.getCurrentSession();
		// Pre-load all locations with their tags into the persistence context so PartyResource can
		// map tag names without issuing one query per location.
		session.createQuery("select distinct l from Location l left join fetch l.tags", Location.class).getResultList();
		return getParties(PartySearch.builder().build());
	}
	
	@Override
	public Party saveParty(@NonNull Party party) {
		sessionFactory.getCurrentSession().saveOrUpdate(party);
		return party;
	}
	
	@Override
	public void deleteParty(@NonNull Party party) {
		Session session = sessionFactory.getCurrentSession();
		session.createQuery("delete from stockmanagement.Party where id = :id").setParameter("id", party.getId())
		        .executeUpdate();
		if (party.getId() != null) {
			session.evict(party);
		}
	}
	
	@Override
	public Location getLocation(@NonNull Integer locationId) {
		return sessionFactory.getCurrentSession().get(Location.class, locationId);
	}
	
	@Override
	public List<Location> getLocationsWithoutParty() {
		return sessionFactory.getCurrentSession().createQuery(
		    "select l from Location l where not exists (select p.id from stockmanagement.Party p where p.location = l)",
		    Location.class).getResultList();
	}
	
	@Override
	public Map<Integer, Integer> getLocationPartyIds(@NonNull Collection<Integer> locationIds) {
		if (locationIds.isEmpty()) {
			return new HashMap<>();
		}
		List<Object[]> rows = sessionFactory.getCurrentSession()
		        .createQuery("select p.location.locationId, p.id from stockmanagement.Party p"
		                + " where p.location.locationId in (:locationIds)",
		            Object[].class)
		        .setParameterList("locationIds", locationIds).getResultList();
		Map<Integer, Integer> result = new HashMap<>();
		for (Object[] row : rows) {
			result.put((Integer) row[0], (Integer) row[1]);
		}
		return result;
	}
	
	@Override
	public Map<String, Integer> getPartyIds(@NonNull Collection<String> uuids) {
		if (uuids.isEmpty()) {
			return new HashMap<>();
		}
		List<Object[]> rows = sessionFactory.getCurrentSession()
		        .createQuery("select p.uuid, p.id from stockmanagement.Party p where p.uuid in (:uuids)", Object[].class)
		        .setParameterList("uuids", uuids).getResultList();
		Map<String, Integer> result = new HashMap<>();
		for (Object[] row : rows) {
			result.put((String) row[0], (Integer) row[1]);
		}
		return result;
	}
	
	@Override
	public Map<Integer, String> getPartyNames(@NonNull Collection<Integer> partyIds) {
		if (partyIds.isEmpty()) {
			return new HashMap<>();
		}
		List<Object[]> rows = sessionFactory.getCurrentSession()
		        .createQuery("select distinct p.id, coalesce(l.name, ss.name) from stockmanagement.Party p"
		                + " left join p.location l left join p.stockSource ss where p.id in (:partyIds)",
		            Object[].class)
		        .setParameterList("partyIds", partyIds).getResultList();
		Map<Integer, String> result = new HashMap<>();
		for (Object[] row : rows) {
			result.put((Integer) row[0], (String) row[1]);
		}
		return result;
	}
	
	private static boolean hasEmptyFilter(PartySearch search) {
		if (isEmpty(search.getPartyIds()) || isEmpty(search.getPartyUuids()) || isEmpty(search.getLocationIds())
		        || isEmpty(search.getLocationUuids())) {
			return true;
		}
		return search.getLocationTags() != null && normalizedTags(search.getLocationTags()).isEmpty();
	}
	
	private static boolean isEmpty(Collection<?> values) {
		return values != null && values.isEmpty();
	}
	
	private static List<String> normalizedTags(Collection<String> tags) {
		return tags.stream().filter(StringUtils::isNotBlank).map(t -> t.trim().toLowerCase(Locale.ROOT)).distinct()
		        .collect(Collectors.toList());
	}
	
	private static List<Predicate> buildPredicates(CriteriaBuilder cb, CriteriaQuery<?> query, Root<Party> root,
	        Join<Party, Location> locationJoin, Join<Party, StockSource> stockSourceJoin, PartySearch search) {
		List<Predicate> predicates = new ArrayList<>();
		if (search.getPartyIds() != null) {
			predicates.add(root.get("id").in(search.getPartyIds()));
		}
		if (search.getPartyUuids() != null) {
			predicates.add(root.get("uuid").in(search.getPartyUuids()));
		}
		if (search.getLocationIds() != null) {
			predicates.add(locationJoin.get("locationId").in(search.getLocationIds()));
		}
		if (search.getLocationUuids() != null) {
			predicates.add(locationJoin.get("uuid").in(search.getLocationUuids()));
		}
		if (search.getLocationTags() != null) {
			List<String> tagNames = normalizedTags(search.getLocationTags());
			Subquery<Integer> tagSubquery = query.subquery(Integer.class);
			Root<Location> locRoot = tagSubquery.from(Location.class);
			Join<Location, LocationTag> tagJoin = locRoot.join("tags");
			tagSubquery.select(locRoot.get("locationId")).where(
			    cb.equal(locRoot.get("locationId"), locationJoin.get("locationId")), cb.isFalse(tagJoin.get("retired")),
			    cb.lower(tagJoin.get("name")).in(tagNames));
			predicates.add(cb.exists(tagSubquery));
		}
		if (Objects.equals(Boolean.TRUE, search.getHasLocation())) {
			predicates.add(cb.isNotNull(root.get("location")));
		} else if (Objects.equals(Boolean.FALSE, search.getHasLocation())) {
			predicates.add(cb.isNull(root.get("location")));
		}
		if (Objects.equals(Boolean.TRUE, search.getHasStockSource())) {
			predicates.add(cb.isNotNull(root.get("stockSource")));
		} else if (Objects.equals(Boolean.FALSE, search.getHasStockSource())) {
			predicates.add(cb.isNull(root.get("stockSource")));
		}
		if (StringUtils.isNotBlank(search.getQuery())) {
			String pattern = "%" + search.getQuery().toLowerCase(Locale.ROOT).replaceAll("[!%_]", "!$0") + "%";
			predicates.add(cb.or(cb.like(cb.lower(locationJoin.get("name")), pattern, '!'),
			    cb.like(cb.lower(stockSourceJoin.get("name")), pattern, '!')));
		}
		if (!search.getIncludeVoided()) {
			predicates.add(cb.isFalse(root.get("voided")));
		}
		if (search.getExcludeRetiredLocations()) {
			predicates.add(cb.or(cb.isNull(root.get("location")), cb.isFalse(locationJoin.get("retired"))));
		}
		return predicates;
	}
}

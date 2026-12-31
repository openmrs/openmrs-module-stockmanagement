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
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.persistence.criteria.Subquery;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.openmrs.Location;
import org.openmrs.api.db.hibernate.HibernateUtil;
import org.openmrs.module.stockmanagement.api.db.PartyDAO;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.PartySearch;

@RequiredArgsConstructor
public class HibernatePartyDAO implements PartyDAO {
	
	private final SessionFactory sessionFactory;
	
	@Override
	public Party getPartyByUuid(@NonNull String uuid) {
		return HibernateUtil.getUniqueEntityByUUID(sessionFactory, Party.class, uuid);
	}
	
	@Override
	public Party getPartyByLocation(@NonNull Location location) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<Party> query = cb.createQuery(Party.class);
		Root<Party> root = query.from(Party.class);
		query.where(cb.equal(root.get("location"), location));
		return session.createQuery(query).uniqueResult();
	}
	
	@Override
	public Party getPartyByStockSource(@NonNull StockSource stockSource) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<Party> query = cb.createQuery(Party.class);
		Root<Party> root = query.from(Party.class);
		query.where(cb.equal(root.get("stockSource"), stockSource));
		return session.createQuery(query).uniqueResult();
	}
	
	@Override
	public List<Party> getAllParties() {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<Party> query = cb.createQuery(Party.class);
		Root<Party> root = query.from(Party.class);
		root.fetch("location", JoinType.LEFT);
		root.fetch("stockSource", JoinType.LEFT);
		query.where(cb.isFalse(root.get("voided")));
		return session.createQuery(query).getResultList();
	}
	
	@Override
	public List<Party> getParties(@NonNull PartySearch search) {
		if (search.getLocations() == null && search.getLocationTags() == null && search.getIds() == null) {
			return Collections.emptyList();
		}
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<Party> query = cb.createQuery(Party.class);
		Root<Party> root = query.from(Party.class);
		List<Predicate> predicates = new ArrayList<>();
		predicates.add(cb.isFalse(root.get("voided")));
		if (search.getLocations() != null) {
			Set<Location> locations = new HashSet<>(search.getLocations());
			if (search.getIncludeDescendantLocations()) {
				for (Location location : search.getLocations()) {
					locations.addAll(location.getDescendantLocations(true));
				}
			}
			if (locations.isEmpty()) {
				return Collections.emptyList();
			}
			predicates.add(root.get("location").in(locations));
		}
		if (search.getLocationTags() != null) {
			if (search.getLocationTags().isEmpty()) {
				return Collections.emptyList();
			}
			Join<Party, Location> location = root.join("location");
			predicates.add(cb.isFalse(location.get("retired")));
			predicates.add(location.join("tags").get("name").in(search.getLocationTags()));
			query.distinct(true);
		}
		if (search.getIds() != null) {
			if (search.getIds().isEmpty()) {
				return Collections.emptyList();
			}
			predicates.add(root.get("id").in(search.getIds()));
		}
		query.select(root).where(predicates.toArray(new Predicate[0]));
		return session.createQuery(query).getResultList();
	}
	
	@Override
	public List<Location> getLocationsWithoutParty() {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<Location> query = cb.createQuery(Location.class);
		Root<Location> location = query.from(Location.class);
		Subquery<Integer> partyOfLocation = query.subquery(Integer.class);
		Root<Party> party = partyOfLocation.from(Party.class);
		partyOfLocation.select(party.get("id")).where(cb.equal(party.get("location"), location));
		query.where(cb.not(cb.exists(partyOfLocation)));
		return session.createQuery(query).getResultList();
	}
	
	@Override
	public Party saveParty(@NonNull Party party) {
		sessionFactory.getCurrentSession().saveOrUpdate(party);
		return party;
	}
}

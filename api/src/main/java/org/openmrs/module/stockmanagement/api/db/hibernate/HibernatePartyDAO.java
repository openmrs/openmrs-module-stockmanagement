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

import java.util.Collection;
import java.util.Collections;
import java.util.List;

import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.JoinType;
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

@RequiredArgsConstructor
public class HibernatePartyDAO implements PartyDAO {
	
	private final SessionFactory sessionFactory;
	
	@Override
	public Party getParty(@NonNull Integer id) {
		return sessionFactory.getCurrentSession().get(Party.class, id);
	}
	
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
	public List<Party> getPartiesByLocations(@NonNull Collection<Location> locations) {
		if (locations.isEmpty()) {
			return Collections.emptyList();
		}
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<Party> query = cb.createQuery(Party.class);
		Root<Party> root = query.from(Party.class);
		query.where(root.get("location").in(locations), cb.isFalse(root.get("voided")));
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

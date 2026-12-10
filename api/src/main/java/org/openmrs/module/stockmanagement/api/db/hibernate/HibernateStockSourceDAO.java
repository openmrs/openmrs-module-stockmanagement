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
import java.util.List;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockSourceSearch;

@RequiredArgsConstructor
public class HibernateStockSourceDAO implements StockSourceDAO {
	
	private final SessionFactory sessionFactory;
	
	@Override
	public StockSource getStockSource(@NonNull Integer id) {
		return sessionFactory.getCurrentSession().get(StockSource.class, id);
	}
	
	@Override
	public StockSource getStockSourceByUuid(@NonNull String uuid) {
		return sessionFactory.getCurrentSession().createQuery("from StockSource where uuid = :uuid", StockSource.class)
		        .setParameter("uuid", uuid).uniqueResult();
	}
	
	@Override
	public List<StockSource> getStockSources(@NonNull StockSourceSearch search) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<StockSource> query = cb.createQuery(StockSource.class);
		Root<StockSource> root = query.from(StockSource.class);
		
		List<Predicate> predicates = new ArrayList<>();
		if (StringUtils.isNotBlank(search.getQuery())) {
			String prefix = search.getQuery().toLowerCase().replaceAll("[!%_]", "!$0") + "%";
			predicates.add(cb.or(cb.like(cb.lower(root.get("name")), prefix, '!'),
			    cb.like(cb.lower(root.get("acronym")), prefix, '!')));
		}
		if (search.getSourceType() != null) {
			predicates.add(cb.equal(root.get("sourceType"), search.getSourceType()));
		}
		if (!search.getIncludeVoided()) {
			predicates.add(cb.isFalse(root.get("voided")));
		}
		
		query.where(predicates.toArray(new Predicate[0])).orderBy(cb.asc(cb.lower(root.get("name"))));
		return session.createQuery(query).getResultList();
	}
	
	@Override
	public StockSource saveStockSource(@NonNull StockSource stockSource) {
		sessionFactory.getCurrentSession().saveOrUpdate(stockSource);
		return stockSource;
	}
}

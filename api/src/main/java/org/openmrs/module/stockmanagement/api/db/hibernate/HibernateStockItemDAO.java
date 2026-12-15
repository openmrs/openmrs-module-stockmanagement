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
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.hibernate.FlushMode;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.openmrs.api.db.hibernate.HibernateUtil;
import org.hibernate.query.Query;
import org.openmrs.Concept;
import org.openmrs.Drug;
import org.openmrs.api.db.hibernate.search.session.SearchSessionFactory;
import org.openmrs.module.stockmanagement.api.db.StockItemDAO;
import org.openmrs.module.stockmanagement.api.model.StockBatch;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUomReference;
import org.openmrs.module.stockmanagement.api.model.StockItemReference;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockBatchSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemPackagingUOMSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemSearch;
import org.openmrs.util.OpenmrsUtil;

@RequiredArgsConstructor
public class HibernateStockItemDAO implements StockItemDAO {
	
	private static final String[] STOCK_ITEM_UNITS = { "purchasePriceUoM", "dispensingUnitPackagingUoM",
	        "defaultStockOperationsUoM", "reorderLevelUOM" };
	
	private final SessionFactory sessionFactory;
	
	private final SearchSessionFactory searchSessionFactory;
	
	@Override
	public StockItem getStockItemByUuid(@NonNull String uuid) {
		return HibernateUtil.getUniqueEntityByUUID(sessionFactory, StockItem.class, uuid);
	}
	
	@Override
	public List<StockItem> getStockItems(@NonNull StockItemSearch search, Integer firstResult, Integer maxResults) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<StockItem> query = cb.createQuery(StockItem.class);
		Root<StockItem> root = query.from(StockItem.class);
		for (String association : Arrays.asList("drug", "concept", "preferredVendor", "dispensingUnit", "category")) {
			root.fetch(association, JoinType.LEFT);
		}
		for (String unit : STOCK_ITEM_UNITS) {
			root.fetch(unit, JoinType.LEFT).fetch("packagingUom", JoinType.LEFT);
		}
		
		query.where(toPredicates(search, cb, root)).orderBy(cb.asc(root.get("id")));
		return page(session.createQuery(query), firstResult, maxResults).getResultList();
	}
	
	@Override
	public long countStockItems(@NonNull StockItemSearch search) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<Long> query = cb.createQuery(Long.class);
		Root<StockItem> root = query.from(StockItem.class);
		query.select(cb.count(root)).where(toPredicates(search, cb, root));
		return session.createQuery(query).getSingleResult();
	}
	
	private Predicate[] toPredicates(StockItemSearch search, CriteriaBuilder cb, Root<StockItem> root) {
		List<Predicate> predicates = new ArrayList<>();
		addIn(predicates, cb, root.get("uuid"), search.getUuids());
		if (search.getDrug() != null) {
			predicates.add(cb.equal(root.get("drug"), search.getDrug()));
		}
		if (search.getConcept() != null) {
			predicates.add(cb.equal(root.get("concept"), search.getConcept()));
		}
		if (search.getIsDrug() != null) {
			predicates.add(search.getIsDrug() ? cb.isNotNull(root.get("drug")) : cb.isNull(root.get("drug")));
		}
		if (search.getCategory() != null) {
			predicates.add(cb.equal(root.get("category"), search.getCategory()));
		}
		
		List<Predicate> anyOf = new ArrayList<>();
		addIn(anyOf, cb, root.get("id"), search.getStockItemIds());
		addIn(anyOf, cb, root.get("drug"), search.getDrugs());
		addIn(anyOf, cb, root.get("concept"), search.getConcepts());
		if (!anyOf.isEmpty()) {
			predicates.add(cb.or(anyOf.toArray(new Predicate[0])));
		}
		
		if (!search.getIncludeVoided()) {
			predicates.add(cb.isFalse(root.get("voided")));
		}
		return predicates.toArray(new Predicate[0]);
	}
	
	@Override
	public List<Integer> searchStockItemIds(@NonNull String text, Boolean isDrug, boolean includeVoided, int maxResults) {
		String[] tokens = text.trim().split("\\+");
		
		return searchSessionFactory.getSearchSession().search(StockItem.class).select(f -> f.id(Integer.class))
		        .where(f -> f.bool().with(b -> {
			        b.minimumShouldMatchNumber(1);
			        b.should(f.bool().with(name -> {
				        name.minimumShouldMatchNumber(1);
				        name.should(f.phrase().field("commonName").matching(text).boost(1.7f));
				        name.should(f.match().field("commonName").matching(text).boost(1.6f));
				        name.should(f.bool().with(prefixes -> {
					        for (String token : tokens) {
						        prefixes.must(f.wildcard().field("commonName").matching(token + "*"));
					        }
				        }).boost(1.3f));
				        name.should(f.match().field("commonName").matching(text).fuzzy(1, 2).boost(1.1f));
			        }));
			        b.should(f.phrase().field("acronym").matching(text).boost(1.6f));
			        if (isDrug != null) {
				        b.filter(f.match().field("isDrug").matching(isDrug));
			        }
			        if (!includeVoided) {
				        b.filter(f.match().field("voided").matching(false));
			        }
		        })).fetchHits(maxResults);
	}
	
	@Override
	public StockItem saveStockItem(@NonNull StockItem stockItem) {
		sessionFactory.getCurrentSession().saveOrUpdate(stockItem);
		return stockItem;
	}
	
	@Override
	public StockItemPackagingUOM getStockItemPackagingUOMByUuid(@NonNull String uuid) {
		return HibernateUtil.getUniqueEntityByUUID(sessionFactory, StockItemPackagingUOM.class, uuid);
	}
	
	@Override
	public List<StockItemPackagingUOM> getStockItemPackagingUOMs(@NonNull StockItemPackagingUOMSearch search,
	        Integer firstResult, Integer maxResults) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<StockItemPackagingUOM> query = cb.createQuery(StockItemPackagingUOM.class);
		Root<StockItemPackagingUOM> root = query.from(StockItemPackagingUOM.class);
		root.fetch("stockItem", JoinType.LEFT).fetch("dispensingUnit", JoinType.LEFT);
		root.fetch("packagingUom", JoinType.LEFT);
		
		query.where(toPredicates(search, cb, root)).orderBy(cb.asc(root.get("id")));
		return page(session.createQuery(query), firstResult, maxResults).getResultList();
	}
	
	@Override
	public long countStockItemPackagingUOMs(@NonNull StockItemPackagingUOMSearch search) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<Long> query = cb.createQuery(Long.class);
		Root<StockItemPackagingUOM> root = query.from(StockItemPackagingUOM.class);
		query.select(cb.count(root)).where(toPredicates(search, cb, root));
		return session.createQuery(query).getSingleResult();
	}
	
	private Predicate[] toPredicates(StockItemPackagingUOMSearch search, CriteriaBuilder cb,
	        Root<StockItemPackagingUOM> root) {
		List<Predicate> predicates = new ArrayList<>();
		addIn(predicates, cb, root.get("uuid"), search.getUuids());
		addIn(predicates, cb, root.get("stockItem").get("id"), search.getStockItemIds());
		addIn(predicates, cb, root.get("stockItem").get("uuid"), search.getStockItemUuids());
		if (!search.getIncludeVoided()) {
			predicates.add(cb.isFalse(root.get("voided")));
		}
		return predicates.toArray(new Predicate[0]);
	}
	
	@Override
	public StockItemPackagingUOM saveStockItemPackagingUOM(@NonNull StockItemPackagingUOM stockItemPackagingUOM) {
		sessionFactory.getCurrentSession().saveOrUpdate(stockItemPackagingUOM);
		return stockItemPackagingUOM;
	}
	
	@Override
	public StockItemReference getStockItemReferenceByUuid(@NonNull String uuid) {
		return HibernateUtil.getUniqueEntityByUUID(sessionFactory, StockItemReference.class, uuid);
	}
	
	@Override
	public List<StockItemReference> getStockItemReferences(@NonNull StockItem stockItem) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<StockItemReference> query = cb.createQuery(StockItemReference.class);
		Root<StockItemReference> root = query.from(StockItemReference.class);
		query.where(cb.equal(root.get("stockItem"), stockItem), cb.isFalse(root.get("voided")));
		return session.createQuery(query).getResultList();
	}
	
	@Override
	public StockItemReference saveStockItemReference(@NonNull StockItemReference stockItemReference) {
		sessionFactory.getCurrentSession().saveOrUpdate(stockItemReference);
		return stockItemReference;
	}
	
	@Override
	public StockItemPackagingUomReference getStockItemPackagingUomReferenceByUuid(@NonNull String uuid) {
		return HibernateUtil.getUniqueEntityByUUID(sessionFactory, StockItemPackagingUomReference.class, uuid);
	}
	
	@Override
	public List<StockItemPackagingUomReference> getStockItemPackagingUomReferences(
	        @NonNull StockItemPackagingUOM stockItemPackagingUOM, boolean includeVoided) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<StockItemPackagingUomReference> query = cb.createQuery(StockItemPackagingUomReference.class);
		Root<StockItemPackagingUomReference> root = query.from(StockItemPackagingUomReference.class);
		List<Predicate> predicates = new ArrayList<>();
		predicates.add(cb.equal(root.get("stockItemPackagingUOM"), stockItemPackagingUOM));
		if (!includeVoided) {
			predicates.add(cb.isFalse(root.get("voided")));
		}
		query.where(predicates.toArray(new Predicate[0]));
		return session.createQuery(query).getResultList();
	}
	
	@Override
	public List<StockItemPackagingUomReference> getStockItemPackagingUomReferences(@NonNull StockSource stockSource,
	        @NonNull String code) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<StockItemPackagingUomReference> query = cb.createQuery(StockItemPackagingUomReference.class);
		Root<StockItemPackagingUomReference> root = query.from(StockItemPackagingUomReference.class);
		query.where(cb.equal(root.get("referenceSource"), stockSource), cb.equal(root.get("stockReferenceCode"), code),
		    cb.isFalse(root.get("voided")));
		return session.createQuery(query).setHibernateFlushMode(FlushMode.MANUAL).getResultList();
	}
	
	@Override
	public StockItemPackagingUomReference saveStockItemPackagingUomReference(
	        @NonNull StockItemPackagingUomReference stockItemPackagingUomReference) {
		Session session = sessionFactory.getCurrentSession();
		session.saveOrUpdate(stockItemPackagingUomReference);
		session.flush();
		return stockItemPackagingUomReference;
	}
	
	@Override
	public StockBatch getStockBatchByUuid(@NonNull String uuid) {
		return HibernateUtil.getUniqueEntityByUUID(sessionFactory, StockBatch.class, uuid);
	}
	
	@Override
	public StockBatch getStockBatch(@NonNull StockItem stockItem, @NonNull String batchNo, Date expiration) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<StockBatch> query = cb.createQuery(StockBatch.class);
		Root<StockBatch> root = query.from(StockBatch.class);
		query.where(cb.equal(root.get("stockItem"), stockItem),
		    cb.equal(cb.lower(root.get("batchNo")), batchNo.toLowerCase()),
		    expiration == null ? cb.isNull(root.get("expiration")) : cb.equal(root.get("expiration"), expiration),
		    cb.isFalse(root.get("voided")));
		return session.createQuery(query).uniqueResult();
	}
	
	@Override
	public List<StockBatch> getStockBatches(@NonNull StockBatchSearch search) {
		Session session = sessionFactory.getCurrentSession();
		CriteriaBuilder cb = session.getCriteriaBuilder();
		CriteriaQuery<StockBatch> query = cb.createQuery(StockBatch.class);
		Root<StockBatch> root = query.from(StockBatch.class);
		root.fetch("stockItem", JoinType.LEFT);
		
		List<Predicate> predicates = new ArrayList<>();
		if (search.getStockItem() != null) {
			predicates.add(cb.equal(root.get("stockItem"), search.getStockItem()));
		}
		addIn(predicates, cb, root.get("id"), search.getStockBatchIds());
		if (search.getExcludeExpired()) {
			predicates.add(cb.or(cb.isNull(root.get("expiration")),
			    cb.greaterThan(root.get("expiration"), OpenmrsUtil.firstSecondOfDay(new Date()))));
		}
		if (!search.getIncludeVoided()) {
			predicates.add(cb.isFalse(root.get("voided")));
		}
		
		query.where(predicates.toArray(new Predicate[0])).orderBy(cb.asc(root.get("id")));
		return session.createQuery(query).getResultList();
	}
	
	@Override
	public StockBatch saveStockBatch(@NonNull StockBatch stockBatch) {
		sessionFactory.getCurrentSession().saveOrUpdate(stockBatch);
		return stockBatch;
	}
	
	@Override
	public List<Drug> getDrugs(@NonNull Collection<Integer> drugIds) {
		if (drugIds.isEmpty()) {
			return Collections.emptyList();
		}
		return sessionFactory.getCurrentSession().createQuery("from Drug where drugId in (:ids)", Drug.class)
		        .setParameterList("ids", drugIds).getResultList();
	}
	
	@Override
	public List<Concept> getConcepts(@NonNull Collection<Integer> conceptIds) {
		if (conceptIds.isEmpty()) {
			return Collections.emptyList();
		}
		return sessionFactory.getCurrentSession().createQuery("from Concept where conceptId in (:ids)", Concept.class)
		        .setParameterList("ids", conceptIds).getResultList();
	}
	
	private <T> Query<T> page(Query<T> query, Integer firstResult, Integer maxResults) {
		if (firstResult != null) {
			query.setFirstResult(firstResult);
		}
		if (maxResults != null) {
			query.setMaxResults(maxResults);
		}
		return query;
	}
	
	/**
	 * Adds nothing for a collection that is left out, and a predicate that matches nothing for an empty
	 * one.
	 */
	private void addIn(List<Predicate> predicates, CriteriaBuilder cb, Expression<?> expression, Collection<?> values) {
		if (values != null) {
			predicates.add(values.isEmpty() ? cb.disjunction() : expression.in(values));
		}
	}
}

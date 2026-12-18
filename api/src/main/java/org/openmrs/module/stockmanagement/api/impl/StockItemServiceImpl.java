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

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import lombok.NonNull;
import org.openmrs.util.LocaleUtility;
import org.openmrs.module.stockmanagement.api.ModuleConstants;
import org.openmrs.api.ConceptService;
import org.openmrs.ConceptSearchResult;
import java.util.ArrayList;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.openmrs.Concept;
import org.openmrs.Drug;
import org.openmrs.api.APIException;
import org.openmrs.api.context.Context;
import org.openmrs.api.impl.BaseOpenmrsService;
import org.openmrs.module.stockmanagement.api.StockItemService;
import org.openmrs.module.stockmanagement.api.dao.StockManagementDao;
import org.openmrs.module.stockmanagement.api.db.PartyDAO;
import org.openmrs.module.stockmanagement.api.db.StockItemDAO;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.dto.ImportResult;
import org.openmrs.module.stockmanagement.api.dto.StockItemInventory;
import org.openmrs.module.stockmanagement.api.dto.StockItemInventorySearchFilter;
import org.openmrs.module.stockmanagement.api.jobs.StockItemImportJob;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockBatch;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUomReference;
import org.openmrs.module.stockmanagement.api.model.StockItemReference;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockBatchSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemPackagingUOMSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemSearch;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@RequiredArgsConstructor
public class StockItemServiceImpl extends BaseOpenmrsService implements StockItemService {
	
	private final StockItemDAO dao;
	
	private final StockSourceDAO stockSourceDAO;
	
	private final StockManagementDao stockManagementDao;
	
	private final PartyDAO partyDAO;
	
	@Override
	@Transactional(readOnly = true)
	public StockItem getStockItemByUuid(String uuid) {
		return uuid == null ? null : dao.getStockItemByUuid(uuid);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<StockItem> getStockItems(@NonNull StockItemSearch search) {
		return getStockItems(search, null, null);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<StockItem> getStockItems(@NonNull StockItemSearch search, Integer firstResult, Integer maxResults) {
		return dao.getStockItems(resolveQuery(search), firstResult, maxResults);
	}
	
	@Override
	@Transactional(readOnly = true)
	public long countStockItems(@NonNull StockItemSearch search) {
		return dao.countStockItems(resolveQuery(search));
	}
	
	/**
	 * Replaces the text of the search with the stock items, drugs and concepts that match it.
	 */
	private StockItemSearch resolveQuery(StockItemSearch search) {
		String query = search.getQuery();
		if (StringUtils.isBlank(query)) {
			return search;
		}
		if (search.getStockItemIds() != null || search.getDrugs() != null || search.getConcepts() != null) {
			throw new IllegalArgumentException(
			        "A stock item search takes a query or stock item ids, drugs and concepts, not both");
		}
		boolean searchDrugs = !Boolean.FALSE.equals(search.getIsDrug());
		boolean searchConcepts = !Boolean.TRUE.equals(search.getIsDrug());
		ConceptService conceptService = Context.getConceptService();
		// The setting caps how many name matches feed the stock item query. Stock item matches use it
		// first; concepts and drugs each get what is left, and drugs also get the share concepts did
		// not use.
		int maxIntermediateResult = Context.getAdministrationService()
		        .getGlobalPropertyValue(ModuleConstants.STOCK_ITEM_SEARCH_MAX_INTERMEDIATE_RESULT, 50);
		
		List<Integer> stockItemIds = dao.searchStockItemIds(query, search.getIsDrug(), search.getIncludeVoided(),
		    maxIntermediateResult);
		maxIntermediateResult = Math.max(0, maxIntermediateResult - stockItemIds.size());
		
		List<Concept> concepts = Collections.emptyList();
		if (searchConcepts) {
			concepts = conceptService
			        .getConcepts(query, new ArrayList<>(LocaleUtility.getLocalesInOrder()), true, null, null, null, null,
			            null, 0, maxIntermediateResult + (searchDrugs ? 0 : maxIntermediateResult))
			        .stream().map(ConceptSearchResult::getConcept).collect(Collectors.toList());
		}
		List<Drug> drugs = Collections.emptyList();
		if (searchDrugs) {
			drugs = conceptService.getDrugs(query, null, true, false, true, 0, maxIntermediateResult
			        + (concepts.isEmpty() ? maxIntermediateResult : Math.max(0, maxIntermediateResult - concepts.size())));
		}
		return search.toBuilder().query(null).stockItemIds(stockItemIds).concepts(concepts).drugs(drugs).build();
	}
	
	@Override
	public StockItem saveStockItem(@NonNull StockItem stockItem) {
		return dao.saveStockItem(stockItem);
	}
	
	@Override
	public StockItem saveStockItem(@NonNull StockItem stockItem, @NonNull StockItemPackagingUOM stockItemPackagingUOM) {
		dao.saveStockItem(stockItem);
		dao.saveStockItemPackagingUOM(stockItemPackagingUOM);
		return stockItem;
	}
	
	// Starts no transaction of its own, so each save the job makes commits on its own unless the
	// caller already has a transaction open.
	@Override
	@Transactional(propagation = Propagation.SUPPORTS)
	public ImportResult importStockItems(@NonNull Path file, boolean hasHeader) {
		StockItemImportJob importJob = new StockItemImportJob(file, hasHeader);
		importJob.execute();
		return (ImportResult) importJob.getResult();
	}
	
	@Override
	@Transactional(readOnly = true)
	public StockItemPackagingUOM getStockItemPackagingUOMByUuid(String uuid) {
		return uuid == null ? null : dao.getStockItemPackagingUOMByUuid(uuid);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<StockItemPackagingUOM> getStockItemPackagingUOMs(@NonNull StockItemPackagingUOMSearch search) {
		return dao.getStockItemPackagingUOMs(search, null, null);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<StockItemPackagingUOM> getStockItemPackagingUOMs(@NonNull StockItemPackagingUOMSearch search,
	        Integer firstResult, Integer maxResults) {
		return dao.getStockItemPackagingUOMs(search, firstResult, maxResults);
	}
	
	@Override
	@Transactional(readOnly = true)
	public long countStockItemPackagingUOMs(@NonNull StockItemPackagingUOMSearch search) {
		return dao.countStockItemPackagingUOMs(search);
	}
	
	@Override
	public StockItemPackagingUOM saveStockItemPackagingUOM(@NonNull StockItemPackagingUOM stockItemPackagingUOM) {
		return dao.saveStockItemPackagingUOM(stockItemPackagingUOM);
	}
	
	@Override
	public StockItemPackagingUOM voidStockItemPackagingUOM(@NonNull StockItemPackagingUOM stockItemPackagingUOM,
	        String reason) {
		return dao.saveStockItemPackagingUOM(stockItemPackagingUOM);
	}
	
	@Override
	@Transactional(readOnly = true)
	public StockItemReference getStockItemReferenceByUuid(String uuid) {
		return uuid == null ? null : dao.getStockItemReferenceByUuid(uuid);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<StockItemReference> getStockItemReferences(@NonNull StockItem stockItem) {
		return dao.getStockItemReferences(stockItem);
	}
	
	@Override
	public StockItemReference saveStockItemReference(@NonNull StockItemReference stockItemReference) {
		return dao.saveStockItemReference(stockItemReference);
	}
	
	@Override
	public StockItemReference voidStockItemReference(@NonNull StockItemReference stockItemReference, String reason) {
		return dao.saveStockItemReference(stockItemReference);
	}
	
	@Override
	@Transactional(readOnly = true)
	public StockItemPackagingUomReference getStockItemPackagingUomReferenceByUuid(String uuid) {
		return uuid == null ? null : dao.getStockItemPackagingUomReferenceByUuid(uuid);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<StockItemPackagingUomReference> getStockItemPackagingUomReferencesByPackagingUom(
	        String stockItemPackagingUomUuid, boolean includeVoided) {
		StockItemPackagingUOM stockItemPackagingUOM = getStockItemPackagingUOMByUuid(stockItemPackagingUomUuid);
		if (stockItemPackagingUOM == null) {
			return Collections.emptyList();
		}
		return dao.getStockItemPackagingUomReferences(stockItemPackagingUOM, includeVoided);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<StockItemPackagingUomReference> getStockItemPackagingUomReferencesBySourceAndCode(String stockSourceUuid,
	        String stockReferenceCode) {
		StockSource stockSource = stockSourceUuid == null ? null : stockSourceDAO.getStockSourceByUuid(stockSourceUuid);
		if (stockSource == null) {
			// an unknown stock source gives an empty result, as an unknown packaging unit does
			return Collections.emptyList();
		}
		if (StringUtils.isBlank(stockReferenceCode)) {
			throw new APIException("Stock reference code is required");
		}
		return getResolvableReferences(stockSource, stockReferenceCode.trim());
	}
	
	// A voided packaging unit or source must not resolve: its references stay stored but dormant,
	// and a client must not be handed a packaging unit uuid that the packaging unit resource
	// answers 404 for.
	private List<StockItemPackagingUomReference> getResolvableReferences(StockSource stockSource,
	        String stockReferenceCode) {
		return dao.getStockItemPackagingUomReferences(stockSource, stockReferenceCode).stream()
		        .filter(reference -> !Boolean.TRUE.equals(reference.getStockItemPackagingUOM().getVoided())
		                && !Boolean.TRUE.equals(reference.getReferenceSource().getVoided()))
		        .collect(Collectors.toList());
	}
	
	@Override
	public StockItemPackagingUomReference saveStockItemPackagingUomReference(StockItemPackagingUomReference reference) {
		if (reference == null) {
			throw new APIException("Stock item packaging UOM reference is required");
		}
		if (Boolean.TRUE.equals(reference.getVoided())) {
			throw new APIException("A voided stock item packaging UOM reference cannot be edited");
		}
		
		StockItemPackagingUOM stockItemPackagingUOM = reference.getStockItemPackagingUOM();
		StockItemPackagingUOM storedPackagingUOM = stockItemPackagingUOM == null ? null
		        : getStockItemPackagingUOMByUuid(stockItemPackagingUOM.getUuid());
		if (stockItemPackagingUOM == null || stockItemPackagingUOM.getId() == null || storedPackagingUOM == null) {
			throw new APIException("Stock item packaging UOM is required and must exist");
		}
		// Test the fetched row, not the caller's object: a detached copy may predate a void.
		if (storedPackagingUOM.getVoided()) {
			throw new APIException("References cannot be created for a voided stock item packaging UOM");
		}
		
		StockSource referenceSource = reference.getReferenceSource();
		StockSource storedSource = referenceSource == null || referenceSource.getUuid() == null ? null
		        : stockSourceDAO.getStockSourceByUuid(referenceSource.getUuid());
		if (referenceSource == null || referenceSource.getId() == null || storedSource == null) {
			throw new APIException("Stock source is required and must exist");
		}
		// A reference of a voided source would never resolve, yet its code would keep occupying
		// the unique key on that source.
		if (Boolean.TRUE.equals(storedSource.getVoided())) {
			throw new APIException("References cannot be created for a voided stock source");
		}
		
		if (StringUtils.isBlank(reference.getStockReferenceCode())) {
			throw new APIException("Stock reference code is required");
		}
		reference.setStockReferenceCode(reference.getStockReferenceCode().trim());
		
		// Voiding adds a suffix to the stored code, and the column is bounded: refuse codes that
		// could no longer hold that suffix, so every active reference can still be voided.
		if (reference.getStockReferenceCode().length() > StockItemPackagingUomReference.maxSaveableCodeLength()) {
			throw new APIException("Stock reference code is too long: a code can be at most "
			        + StockItemPackagingUomReference.maxSaveableCodeLength()
			        + " characters so voiding can append its (voided <id>) suffix");
		}
		
		// Mirrors the unique key on stock source and code. Voided references are left out because
		// voiding changes their stored code. References of a voided packaging unit or source still
		// hold the key, so they count too.
		List<StockItemPackagingUomReference> matches = dao.getStockItemPackagingUomReferences(referenceSource,
		    reference.getStockReferenceCode());
		if (!matches.isEmpty() && !matches.get(0).getId().equals(reference.getId())) {
			throw new APIException("Stock item packaging UOM reference code " + reference.getStockReferenceCode()
			        + " already exists for the given stock source (reference " + matches.get(0).getUuid() + ")");
		}
		
		return dao.saveStockItemPackagingUomReference(reference);
	}
	
	@Override
	public void voidStockItemPackagingUomReference(String uuid, String reason) {
		if (StringUtils.isBlank(uuid)) {
			throw new APIException("Stock item packaging UOM reference uuid is required");
		}
		StockItemPackagingUomReference reference = dao.getStockItemPackagingUomReferenceByUuid(uuid);
		if (reference == null) {
			throw new APIException("Stock item packaging UOM reference not found");
		}
		if (reference.getVoided()) {
			return;
		}
		// Work out the new code before changing the reference, so that a failed void leaves it
		// untouched. A stored code can be longer than save allows, and then the suffix does not fit.
		String voidedCode = StockItemPackagingUomReference.voidedCode(reference.getStockReferenceCode(), reference.getId());
		if (voidedCode.length() > StockItemPackagingUomReference.CODE_MAX_LENGTH) {
			throw new APIException(
			        "The stock reference code is too long to be voided: appending the (voided <id>) suffix would exceed "
			                + StockItemPackagingUomReference.CODE_MAX_LENGTH + " characters");
		}
		reference.setVoided(true);
		reference.setDateVoided(new Date());
		reference.setVoidedBy(Context.getAuthenticatedUser());
		reference.setVoidReason(reason);
		// The unique key on stock source and code covers voided rows too, so the suffix frees the
		// original code for another reference of the same source.
		reference.setStockReferenceCode(voidedCode);
		dao.saveStockItemPackagingUomReference(reference);
	}
	
	@Override
	@Transactional(readOnly = true)
	public StockBatch getStockBatchByUuid(String uuid) {
		return uuid == null ? null : dao.getStockBatchByUuid(uuid);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<StockBatch> getStockBatches(@NonNull StockBatchSearch search) {
		List<StockBatch> stockBatches = dao.getStockBatches(search);
		if (stockBatches.isEmpty() || search.getLocation() == null) {
			return stockBatches;
		}
		Party party = partyDAO.getPartyByLocation(search.getLocation());
		if (party == null) {
			return Collections.emptyList();
		}
		
		StockItemInventorySearchFilter inventoryFilter = new StockItemInventorySearchFilter();
		inventoryFilter.setItemGroupFilters(stockBatches.stream().map(stockBatch -> {
			StockItemInventorySearchFilter.ItemGroupFilter batchAtParty = new StockItemInventorySearchFilter.ItemGroupFilter();
			batchAtParty.setStockBatchIds(Collections.singletonList(stockBatch.getId()));
			batchAtParty.setPartyIds(Collections.singletonList(party.getId()));
			return batchAtParty;
		}).collect(Collectors.toList()));
		List<StockItemInventory> inventory = stockManagementDao.getStockItemInventory(inventoryFilter, null).getData();
		return stockBatches.stream()
		        .filter(stockBatch -> inventory.stream()
		                .anyMatch(row -> row.getStockBatchId().equals(stockBatch.getId())
		                        && (!search.getExcludeEmptyStock() || row.getQuantity().compareTo(BigDecimal.ZERO) > 0)))
		        .collect(Collectors.toList());
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<Drug> getDrugs(@NonNull Collection<Integer> drugIds) {
		return dao.getDrugs(drugIds);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<Concept> getConcepts(@NonNull Collection<Integer> conceptIds) {
		return dao.getConcepts(conceptIds);
	}
}

/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.db;

import java.util.Collection;
import java.util.Date;
import java.util.List;

import lombok.NonNull;
import org.openmrs.Concept;
import org.openmrs.Drug;
import org.openmrs.module.stockmanagement.api.model.StockBatch;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUomReference;
import org.openmrs.module.stockmanagement.api.model.StockItemReference;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockBatchSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemPackagingUOMSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemSearch;

public interface StockItemDAO {
	
	/**
	 * @return the stock item, or null when there is none with this uuid
	 */
	StockItem getStockItemByUuid(@NonNull String uuid);
	
	/**
	 * @param firstResult the number of matches to skip, or null to start at the first
	 * @param maxResults the most matches to return, or null for all of them
	 * @return the matching stock items ordered by id, each with its drug, concepts, preferred vendor
	 *         and units loaded. The query of the search is ignored; the service resolves it.
	 */
	List<StockItem> getStockItems(@NonNull StockItemSearch search, Integer firstResult, Integer maxResults);
	
	long countStockItems(@NonNull StockItemSearch search);
	
	/**
	 * Searches the full-text index of stock item common names and acronyms.
	 * 
	 * @param isDrug true to match only stock items of a drug, false only those of a concept alone, null
	 *            for both
	 * @return the ids of at most maxResults matching stock items, best match first
	 */
	List<Integer> searchStockItemIds(@NonNull String text, Boolean isDrug, boolean includeVoided, int maxResults);
	
	StockItem saveStockItem(@NonNull StockItem stockItem);
	
	/**
	 * @return the packaging unit, or null when there is none with this uuid
	 */
	StockItemPackagingUOM getStockItemPackagingUOMByUuid(@NonNull String uuid);
	
	/**
	 * @param firstResult the number of matches to skip, or null to start at the first
	 * @param maxResults the most matches to return, or null for all of them
	 * @return the matching packaging units ordered by id, each with its stock item and unit concept
	 *         loaded
	 */
	List<StockItemPackagingUOM> getStockItemPackagingUOMs(@NonNull StockItemPackagingUOMSearch search, Integer firstResult,
	        Integer maxResults);
	
	long countStockItemPackagingUOMs(@NonNull StockItemPackagingUOMSearch search);
	
	StockItemPackagingUOM saveStockItemPackagingUOM(@NonNull StockItemPackagingUOM stockItemPackagingUOM);
	
	/**
	 * @return the reference, or null when there is none with this uuid
	 */
	StockItemReference getStockItemReferenceByUuid(@NonNull String uuid);
	
	/**
	 * @return the references of the stock item that are not voided
	 */
	List<StockItemReference> getStockItemReferences(@NonNull StockItem stockItem);
	
	StockItemReference saveStockItemReference(@NonNull StockItemReference stockItemReference);
	
	/**
	 * @return the reference, or null when there is none with this uuid
	 */
	StockItemPackagingUomReference getStockItemPackagingUomReferenceByUuid(@NonNull String uuid);
	
	List<StockItemPackagingUomReference> getStockItemPackagingUomReferences(
	        @NonNull StockItemPackagingUOM stockItemPackagingUOM, boolean includeVoided);
	
	/**
	 * Reads without flushing the session first, so an unsaved change to a reference's code does not hit
	 * the unique key before it can be checked against the result.
	 * 
	 * @return the references of the stock source with this code that are not voided
	 */
	List<StockItemPackagingUomReference> getStockItemPackagingUomReferences(@NonNull StockSource stockSource,
	        @NonNull String code);
	
	/**
	 * Saves the reference and flushes it, so that later checks in the same transaction see it.
	 */
	StockItemPackagingUomReference saveStockItemPackagingUomReference(
	        @NonNull StockItemPackagingUomReference stockItemPackagingUomReference);
	
	/**
	 * @return the stock batch, or null when there is none with this uuid
	 */
	StockBatch getStockBatchByUuid(@NonNull String uuid);
	
	/**
	 * @param expiration the expiry date of the batch, or null for a batch that has none
	 * @return the batch of the stock item that is not voided and has this batch number, ignoring case,
	 *         and this expiry date, or null when there is none
	 */
	StockBatch getStockBatch(@NonNull StockItem stockItem, @NonNull String batchNo, Date expiration);
	
	/**
	 * Ignores the location criteria of the search.
	 * 
	 * @return the matching stock batches ordered by id
	 */
	List<StockBatch> getStockBatches(@NonNull StockBatchSearch search);
	
	StockBatch saveStockBatch(@NonNull StockBatch stockBatch);
	
	List<Drug> getDrugs(@NonNull Collection<Integer> drugIds);
	
	List<Concept> getConcepts(@NonNull Collection<Integer> conceptIds);
}

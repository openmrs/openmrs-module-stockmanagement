/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api;

import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

import lombok.NonNull;
import org.openmrs.Concept;
import org.openmrs.Drug;
import org.openmrs.annotation.Authorized;
import org.openmrs.api.OpenmrsService;
import org.openmrs.module.stockmanagement.api.dto.ImportResult;
import org.openmrs.module.stockmanagement.api.model.StockBatch;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUomReference;
import org.openmrs.module.stockmanagement.api.model.StockItemReference;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockBatchSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemPackagingUOMSearch;
import org.openmrs.module.stockmanagement.api.search.StockItemSearch;

/**
 * Manages stock items, the drugs and other supplies that are kept in stock, together with their
 * packaging units, the codes stock sources know them by, and their batches.
 */
public interface StockItemService extends OpenmrsService {
	
	/**
	 * @return the stock item, or null when the uuid is null or matches none
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	StockItem getStockItemByUuid(String uuid);
	
	/**
	 * @return the matching stock items ordered by id
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	List<StockItem> getStockItems(@NonNull StockItemSearch search);
	
	/**
	 * @param firstResult the number of matches to skip, or null to start at the first
	 * @param maxResults the most matches to return, or null for all of them
	 * @return a page of the matching stock items ordered by id
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	List<StockItem> getStockItems(@NonNull StockItemSearch search, Integer firstResult, Integer maxResults);
	
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	long countStockItems(@NonNull StockItemSearch search);
	
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE)
	StockItem saveStockItem(@NonNull StockItem stockItem);
	
	/**
	 * Saves a stock item together with one of its packaging units, for when each refers to the other
	 * and neither can be saved first.
	 */
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE)
	StockItem saveStockItem(@NonNull StockItem stockItem, @NonNull StockItemPackagingUOM stockItemPackagingUOM);
	
	/**
	 * Creates and updates stock items from the rows of a CSV file. A row that fails its checks is
	 * skipped and listed in the result. An exception while saving stops the import at that row and is
	 * listed in the result. The saves are not undone when the import stops, unless the caller has a
	 * transaction open, in which case they all belong to it.
	 */
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE)
	ImportResult importStockItems(@NonNull Path file, boolean hasHeader);
	
	/**
	 * @return the packaging unit, or null when the uuid is null or matches none
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	StockItemPackagingUOM getStockItemPackagingUOMByUuid(String uuid);
	
	/**
	 * @return the matching packaging units ordered by id
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	List<StockItemPackagingUOM> getStockItemPackagingUOMs(@NonNull StockItemPackagingUOMSearch search);
	
	/**
	 * @param firstResult the number of matches to skip, or null to start at the first
	 * @param maxResults the most matches to return, or null for all of them
	 * @return a page of the matching packaging units ordered by id
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	List<StockItemPackagingUOM> getStockItemPackagingUOMs(@NonNull StockItemPackagingUOMSearch search, Integer firstResult,
	        Integer maxResults);
	
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	long countStockItemPackagingUOMs(@NonNull StockItemPackagingUOMSearch search);
	
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE)
	StockItemPackagingUOM saveStockItemPackagingUOM(@NonNull StockItemPackagingUOM stockItemPackagingUOM);
	
	@Authorized(Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE)
	StockItemPackagingUOM voidStockItemPackagingUOM(@NonNull StockItemPackagingUOM stockItemPackagingUOM, String reason);
	
	/**
	 * @return the reference, or null when the uuid is null or matches none
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	StockItemReference getStockItemReferenceByUuid(String uuid);
	
	/**
	 * @return the references of the stock item that are not voided
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	List<StockItemReference> getStockItemReferences(@NonNull StockItem stockItem);
	
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	StockItemReference saveStockItemReference(@NonNull StockItemReference stockItemReference);
	
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	StockItemReference voidStockItemReference(@NonNull StockItemReference stockItemReference, String reason);
	
	/**
	 * @return the reference, or null when the uuid is null or matches none
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	StockItemPackagingUomReference getStockItemPackagingUomReferenceByUuid(String uuid);
	
	/**
	 * @return the references of the packaging unit, or an empty list when the uuid matches no packaging
	 *         unit
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	List<StockItemPackagingUomReference> getStockItemPackagingUomReferencesByPackagingUom(String stockItemPackagingUomUuid,
	        boolean includeVoided);
	
	/**
	 * Leaves out references whose packaging unit or stock source is voided.
	 * 
	 * @return the references of the stock source with this code, or an empty list when the uuid matches
	 *         no stock source
	 */
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	List<StockItemPackagingUomReference> getStockItemPackagingUomReferencesBySourceAndCode(String stockSourceUuid,
	        String stockReferenceCode);
	
	/**
	 * Saves a reference after checking that its packaging unit and stock source exist and are not
	 * voided, and that the stock source has no other reference with the same code.
	 */
	@Authorized(value = { Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE }, requireAll = true)
	StockItemPackagingUomReference saveStockItemPackagingUomReference(
	        StockItemPackagingUomReference stockItemPackagingUomReference);
	
	/**
	 * Voids a reference and adds a suffix to its code, so that the stock source can use the code for
	 * another reference. Does nothing when the reference is already voided.
	 */
	@Authorized(value = { Privileges.APP_STOCKMANAGEMENT_STOCKITEMS,
	        Privileges.TASK_STOCKMANAGEMENT_STOCKITEMS_MUTATE }, requireAll = true)
	void voidStockItemPackagingUomReference(String uuid, String reason);
	
	/**
	 * @return the stock batch, or null when the uuid is null or matches none
	 */
	@Authorized(value = { Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS,
	        Privileges.APP_STOCKMANAGEMENT_STOCKITEMS }, requireAll = false)
	StockBatch getStockBatchByUuid(String uuid);
	
	/**
	 * @return the matching stock batches ordered by id
	 */
	@Authorized(value = { Privileges.APP_STOCKMANAGEMENT_STOCKOPERATIONS,
	        Privileges.APP_STOCKMANAGEMENT_STOCKITEMS }, requireAll = false)
	List<StockBatch> getStockBatches(@NonNull StockBatchSearch search);
	
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	List<Drug> getDrugs(@NonNull Collection<Integer> drugIds);
	
	@Authorized(Privileges.APP_STOCKMANAGEMENT_STOCKITEMS)
	List<Concept> getConcepts(@NonNull Collection<Integer> conceptIds);
}

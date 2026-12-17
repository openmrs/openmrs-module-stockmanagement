/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.openmrs.Concept;
import org.openmrs.module.stockmanagement.api.dto.StockBatchDTO;
import org.openmrs.module.stockmanagement.api.dto.StockItemDTO;
import org.openmrs.module.stockmanagement.api.dto.StockItemPackagingUOMDTO;
import org.openmrs.module.stockmanagement.api.model.StockBatch;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;

/**
 * Builds DTOs from stock items, packaging units and stock batches, for the REST resources and the
 * stock operation and inventory code.
 */
// TODO O3-6326: delete this class together with the DTOs it builds
@RequiredArgsConstructor
public class StockItemDTOConverter {
	
	/**
	 * Looks up the display names of concepts by their ids, so that a whole page of DTOs costs one query
	 * for names.
	 */
	private final Function<List<Integer>, Map<Integer, String>> conceptNames;
	
	public List<StockItemDTO> toStockItemDTOs(@NonNull Collection<StockItem> stockItems) {
		Map<Integer, String> names = conceptNames.apply(
		    stockItems.stream().flatMap(stockItem -> Arrays
		            .asList(stockItem.getConcept(), stockItem.getDispensingUnit(), stockItem.getCategory(),
		                unitConcept(stockItem.getPurchasePriceUoM()), unitConcept(stockItem.getDispensingUnitPackagingUoM()),
		                unitConcept(stockItem.getDefaultStockOperationsUoM()), unitConcept(stockItem.getReorderLevelUOM()))
		            .stream()).filter(Objects::nonNull).map(Concept::getConceptId).distinct().collect(Collectors.toList()));
		
		List<StockItemDTO> dtos = new ArrayList<>();
		for (StockItem stockItem : stockItems) {
			StockItemDTO dto = new StockItemDTO();
			dto.setId(stockItem.getId());
			dto.setUuid(stockItem.getUuid());
			dto.setHasExpiration(stockItem.getHasExpiration());
			dto.setCommonName(stockItem.getCommonName());
			dto.setAcronym(stockItem.getAcronym());
			dto.setExpiryNotice(stockItem.getExpiryNotice());
			dto.setVoided(stockItem.getVoided());
			dto.setDateCreated(stockItem.getDateCreated());
			if (stockItem.getCreator() != null) {
				dto.setCreator(stockItem.getCreator().getUserId());
				dto.setCreatorGivenName(stockItem.getCreator().getGivenName());
				dto.setCreatorFamilyName(stockItem.getCreator().getFamilyName());
			}
			if (stockItem.getDrug() != null) {
				dto.setDrugId(stockItem.getDrug().getDrugId());
				dto.setDrugUuid(stockItem.getDrug().getUuid());
				dto.setDrugName(stockItem.getDrug().getName());
			}
			if (stockItem.getConcept() != null) {
				dto.setConceptId(stockItem.getConcept().getConceptId());
				dto.setConceptUuid(stockItem.getConcept().getUuid());
				dto.setConceptName(names.get(dto.getConceptId()));
			}
			if (stockItem.getPreferredVendor() != null) {
				dto.setPreferredVendorId(stockItem.getPreferredVendor().getId());
				dto.setPreferredVendorUuid(stockItem.getPreferredVendor().getUuid());
				dto.setPreferredVendorName(stockItem.getPreferredVendor().getName());
			}
			if (stockItem.getDispensingUnit() != null) {
				dto.setDispensingUnitId(stockItem.getDispensingUnit().getConceptId());
				dto.setDispensingUnitUuid(stockItem.getDispensingUnit().getUuid());
				dto.setDispensingUnitName(names.get(dto.getDispensingUnitId()));
			}
			if (stockItem.getCategory() != null) {
				dto.setCategoryId(stockItem.getCategory().getConceptId());
				dto.setCategoryUuid(stockItem.getCategory().getUuid());
				dto.setCategoryName(names.get(dto.getCategoryId()));
			}
			dto.setPurchasePrice(stockItem.getPurchasePrice());
			StockItemPackagingUOM unit = stockItem.getPurchasePriceUoM();
			if (unit != null) {
				dto.setPurchasePriceUoMId(unit.getId());
				dto.setPurchasePriceUoMUuid(unit.getUuid());
				dto.setPurchasePriceUoMFactor(unit.getFactor());
				dto.setPurchasePriceConceptId(unit.getPackagingUom().getConceptId());
				dto.setPurchasePriceUoMName(names.get(dto.getPurchasePriceConceptId()));
			}
			unit = stockItem.getDispensingUnitPackagingUoM();
			if (unit != null) {
				dto.setDispensingUnitPackagingUoMId(unit.getId());
				dto.setDispensingUnitPackagingUoMUuid(unit.getUuid());
				dto.setDispensingUnitPackagingUoMFactor(unit.getFactor());
				dto.setDispensingUnitPackagingConceptId(unit.getPackagingUom().getConceptId());
				dto.setDispensingUnitPackagingUoMName(names.get(dto.getDispensingUnitPackagingConceptId()));
			}
			unit = stockItem.getDefaultStockOperationsUoM();
			if (unit != null) {
				dto.setDefaultStockOperationsUoMId(unit.getId());
				dto.setDefaultStockOperationsUoMUuid(unit.getUuid());
				dto.setDefaultStockOperationsUoMFactor(unit.getFactor());
				dto.setDefaultStockOperationsConceptId(unit.getPackagingUom().getConceptId());
				dto.setDefaultStockOperationsUoMName(names.get(dto.getDefaultStockOperationsConceptId()));
			}
			dto.setReorderLevel(stockItem.getReorderLevel());
			unit = stockItem.getReorderLevelUOM();
			if (unit != null) {
				dto.setReorderLevelUoMId(unit.getId());
				dto.setReorderLevelUoMUuid(unit.getUuid());
				dto.setReorderLevelUoMFactor(unit.getFactor());
				dto.setReorderLevelConceptId(unit.getPackagingUom().getConceptId());
				dto.setReorderLevelUoMName(names.get(dto.getReorderLevelConceptId()));
			}
			dtos.add(dto);
		}
		return dtos;
	}
	
	/**
	 * @param includeDispensingUnit whether to also fill in the dispensing unit of each packaging unit's
	 *            stock item
	 */
	public List<StockItemPackagingUOMDTO> toStockItemPackagingUOMDTOs(@NonNull Collection<StockItemPackagingUOM> units,
	        boolean includeDispensingUnit) {
		Map<Integer, String> names = conceptNames.apply(units.stream()
		        .flatMap(unit -> Arrays.asList(unit.getPackagingUom(),
		            includeDispensingUnit ? unit.getStockItem().getDispensingUnit() : null).stream())
		        .filter(Objects::nonNull).map(Concept::getConceptId).distinct().collect(Collectors.toList()));
		
		List<StockItemPackagingUOMDTO> dtos = new ArrayList<>();
		for (StockItemPackagingUOM unit : units) {
			StockItem stockItem = unit.getStockItem();
			StockItemPackagingUOMDTO dto = new StockItemPackagingUOMDTO();
			dto.setId(unit.getId());
			dto.setUuid(unit.getUuid());
			dto.setVoided(unit.getVoided());
			dto.setFactor(unit.getFactor());
			dto.setPackagingUomId(unit.getPackagingUom().getConceptId());
			dto.setPackagingUomUuid(unit.getPackagingUom().getUuid());
			dto.setPackagingUomName(names.get(dto.getPackagingUomId()));
			dto.setStockItemId(stockItem.getId());
			dto.setStockItemUuid(stockItem.getUuid());
			dto.setIsDefaultStockOperationsUoM(isSameUnit(unit, stockItem.getDefaultStockOperationsUoM()));
			dto.setIsDispensingUnit(isSameUnit(unit, stockItem.getDispensingUnitPackagingUoM()));
			if (includeDispensingUnit && stockItem.getDispensingUnit() != null) {
				dto.setStockItemDispensingUnitId(stockItem.getDispensingUnit().getConceptId());
				dto.setStockItemDispensingUnitName(names.get(dto.getStockItemDispensingUnitId()));
			}
			dtos.add(dto);
		}
		return dtos;
	}
	
	public StockBatchDTO toStockBatchDTO(@NonNull StockBatch stockBatch) {
		StockBatchDTO dto = new StockBatchDTO();
		dto.setId(stockBatch.getId());
		dto.setUuid(stockBatch.getUuid());
		dto.setStockItemUuid(stockBatch.getStockItem().getUuid());
		dto.setBatchNo(stockBatch.getBatchNo());
		dto.setExpiration(stockBatch.getExpiration());
		dto.setExpiryNotificationDate(stockBatch.getExpiryNotificationDate());
		dto.setVoided(stockBatch.getVoided());
		return dto;
	}
	
	// Compares ids, which does not load the other unit when it is still a lazy proxy.
	private boolean isSameUnit(StockItemPackagingUOM unit, StockItemPackagingUOM other) {
		return other != null && unit.getId().equals(other.getId());
	}
	
	private Concept unitConcept(StockItemPackagingUOM unit) {
		return unit == null ? null : unit.getPackagingUom();
	}
}

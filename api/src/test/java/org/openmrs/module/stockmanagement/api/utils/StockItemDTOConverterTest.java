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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Concept;
import org.openmrs.Drug;
import org.openmrs.module.stockmanagement.api.dto.StockItemDTO;
import org.openmrs.module.stockmanagement.api.dto.StockItemPackagingUOMDTO;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.model.StockSource;

public class StockItemDTOConverterTest {
	
	private final Map<Integer, String> names = new HashMap<>();
	
	private final StockItemDTOConverter converter = new StockItemDTOConverter(
	        conceptIds -> conceptIds.stream().collect(java.util.stream.Collectors.toMap(id -> id, names::get)));
	
	private StockItem stockItem;
	
	private StockItemPackagingUOM tablet;
	
	private StockItemPackagingUOM box;
	
	@BeforeEach
	public void setup() {
		Drug drug = new Drug(3);
		drug.setName("Aspirin 81mg");
		
		stockItem = new StockItem();
		stockItem.setId(1);
		stockItem.setDrug(drug);
		stockItem.setConcept(concept(10, "Aspirin"));
		stockItem.setDispensingUnit(concept(11, "Tablet"));
		stockItem.setCategory(concept(12, "Drugs"));
		stockItem.setCommonName("ASA");
		stockItem.setHasExpiration(true);
		StockSource vendor = new StockSource();
		vendor.setName("Medical Stores");
		stockItem.setPreferredVendor(vendor);
		
		tablet = packagingUom(21, stockItem.getDispensingUnit(), BigDecimal.ONE);
		box = packagingUom(22, concept(13, "Box"), BigDecimal.valueOf(100));
		stockItem.setDispensingUnitPackagingUoM(tablet);
		stockItem.setDefaultStockOperationsUoM(box);
		stockItem.setPurchasePriceUoM(box);
		stockItem.setPurchasePrice(BigDecimal.valueOf(250));
	}
	
	@Test
	public void toStockItemDTOs_shouldNameTheDrugConceptCategoryAndVendor() {
		StockItemDTO dto = converter.toStockItemDTOs(Collections.singletonList(stockItem)).get(0);
		
		assertEquals("Aspirin 81mg", dto.getDrugName());
		assertEquals("Aspirin", dto.getConceptName());
		assertEquals("Tablet", dto.getDispensingUnitName());
		assertEquals("Drugs", dto.getCategoryName());
		assertEquals("Medical Stores", dto.getPreferredVendorName());
		assertEquals("ASA", dto.getCommonName());
		assertTrue(dto.getHasExpiration());
	}
	
	@Test
	public void toStockItemDTOs_shouldDescribeEachPackagingUnitTheStockItemUses() {
		StockItemDTO dto = converter.toStockItemDTOs(Collections.singletonList(stockItem)).get(0);
		
		assertEquals(box.getUuid(), dto.getPurchasePriceUoMUuid());
		assertEquals("Box", dto.getPurchasePriceUoMName());
		assertEquals(BigDecimal.valueOf(100), dto.getPurchasePriceUoMFactor());
		assertEquals(BigDecimal.valueOf(250), dto.getPurchasePrice());
		assertEquals(tablet.getUuid(), dto.getDispensingUnitPackagingUoMUuid());
		assertEquals("Tablet", dto.getDispensingUnitPackagingUoMName());
		assertEquals(box.getUuid(), dto.getDefaultStockOperationsUoMUuid());
		assertEquals("Box", dto.getDefaultStockOperationsUoMName());
		assertNull(dto.getReorderLevelUoMUuid());
	}
	
	@Test
	public void toStockItemPackagingUOMDTOs_shouldMarkTheDispensingAndDefaultStockOperationUnits() {
		List<StockItemPackagingUOMDTO> dtos = converter.toStockItemPackagingUOMDTOs(Arrays.asList(tablet, box), false);
		
		assertEquals("Tablet", dtos.get(0).getPackagingUomName());
		assertTrue(dtos.get(0).getIsDispensingUnit());
		assertFalse(dtos.get(0).getIsDefaultStockOperationsUoM());
		assertEquals("Box", dtos.get(1).getPackagingUomName());
		assertEquals(BigDecimal.valueOf(100), dtos.get(1).getFactor());
		assertEquals(stockItem.getUuid(), dtos.get(1).getStockItemUuid());
		assertFalse(dtos.get(1).getIsDispensingUnit());
		assertTrue(dtos.get(1).getIsDefaultStockOperationsUoM());
	}
	
	@Test
	public void toStockItemPackagingUOMDTOs_shouldNameTheDispensingUnitOfTheStockItemOnlyWhenAsked() {
		assertEquals("Tablet", converter.toStockItemPackagingUOMDTOs(Collections.singletonList(box), true).get(0)
		        .getStockItemDispensingUnitName());
		assertNull(converter.toStockItemPackagingUOMDTOs(Collections.singletonList(box), false).get(0)
		        .getStockItemDispensingUnitName());
	}
	
	private Concept concept(int id, String name) {
		names.put(id, name);
		return new Concept(id);
	}
	
	private StockItemPackagingUOM packagingUom(int id, Concept unit, BigDecimal factor) {
		StockItemPackagingUOM packagingUom = new StockItemPackagingUOM();
		packagingUom.setId(id);
		packagingUom.setStockItem(stockItem);
		packagingUom.setPackagingUom(unit);
		packagingUom.setFactor(factor);
		return packagingUom;
	}
}

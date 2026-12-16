/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.validator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Concept;
import org.openmrs.Drug;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.db.StockItemDAO;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.BindException;
import org.springframework.validation.Errors;

public class StockItemValidatorTest extends BaseModuleContextSensitiveTest {
	
	private static final String TEST_DATA = "org/openmrs/module/stockmanagement/api/StockItemTestData.xml";
	
	private final StockItemValidator validator = new StockItemValidator();
	
	@Autowired
	private StockItemDAO dao;
	
	@BeforeEach
	public void setup() {
		executeDataSet(TEST_DATA);
	}
	
	@Test
	public void validate_shouldAcceptANewStockItemForADrugThatHasNone() {
		Drug drugWithoutStockItem = Context.getConceptService().getDrug(2);
		
		assertFalse(validate(newStockItem(drugWithoutStockItem, drugWithoutStockItem.getConcept())).hasErrors());
	}
	
	@Test
	public void validate_shouldRejectAStockItemWithNeitherDrugNorConcept() {
		assertEquals("stockmanagement.stockitem.drugorconceptrequired",
		    validate(newStockItem(null, null)).getFieldError("drug").getCode());
	}
	
	@Test
	public void validate_shouldRejectANewStockItemForADrugThatAlreadyHasOne() {
		Drug drugOfAVoidedStockItem = Context.getConceptService().getDrug(3);
		
		assertEquals("stockmanagement.stockitem.drugexists",
		    validate(newStockItem(drugOfAVoidedStockItem, drugOfAVoidedStockItem.getConcept())).getFieldError("drug")
		            .getCode());
	}
	
	@Test
	public void validate_shouldRejectANewStockItemForAConceptThatAlreadyHasOneWithoutADrug() {
		Concept conceptOfAStockItem = Context.getConceptService().getConcept(5497);
		
		assertEquals("stockmanagement.stockitem.conceptexists",
		    validate(newStockItem(null, conceptOfAStockItem)).getFieldError("concept").getCode());
	}
	
	@Test
	public void validate_shouldAcceptANewStockItemForTheConceptOfADrugThatHasAStockItem() {
		Concept conceptOfADrugWithAStockItem = Context.getConceptService().getDrug(11).getConcept();
		
		assertFalse(validate(newStockItem(null, conceptOfADrugWithAStockItem)).hasErrors());
	}
	
	@Test
	public void validate_shouldAcceptAStockItemThatIsAlreadySaved() {
		assertFalse(validate(dao.getStockItemByUuid("10000000-0000-0000-0000-000000000001")).hasErrors());
	}
	
	@Test
	public void validate_shouldRejectPackagingUnitsOfAnotherStockItem() {
		StockItem stockItem = dao.getStockItemByUuid("10000000-0000-0000-0000-000000000001");
		StockItemPackagingUOM unitOfAnotherItem = dao.getStockItemPackagingUOMByUuid("20000000-0000-0000-0000-000000000002");
		stockItem.setPurchasePriceUoM(unitOfAnotherItem);
		stockItem.setReorderLevelUOM(unitOfAnotherItem);
		stockItem.setDispensingUnitPackagingUoM(unitOfAnotherItem);
		stockItem.setDefaultStockOperationsUoM(unitOfAnotherItem);
		
		Errors errors = validate(stockItem);
		
		assertEquals("stockmanagement.stockitem.purchasepriceuomnotrelatedtostockitem",
		    errors.getFieldError("purchasePriceUoM").getCode());
		assertEquals("stockmanagement.stockitem.reorderleveluomnotrelatedtostockitem",
		    errors.getFieldError("reorderLevelUOM").getCode());
		assertEquals("stockmanagement.stockitem.dispensingunituomnotrelatedtostockitem",
		    errors.getFieldError("dispensingUnitPackagingUoM").getCode());
		assertEquals("stockmanagement.stockitem.defaultstockoperationsuomnotrelatedtostockitem",
		    errors.getFieldError("defaultStockOperationsUoM").getCode());
	}
	
	private StockItem newStockItem(Drug drug, Concept concept) {
		StockItem stockItem = new StockItem();
		stockItem.setDrug(drug);
		stockItem.setConcept(concept);
		stockItem.setIsDrug(drug != null);
		stockItem.setHasExpiration(false);
		return stockItem;
	}
	
	private Errors validate(StockItem stockItem) {
		Errors errors = new BindException(stockItem, "stockItem");
		validator.validate(stockItem, errors);
		return errors;
	}
}

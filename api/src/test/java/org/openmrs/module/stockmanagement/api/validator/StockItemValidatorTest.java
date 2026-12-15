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

import java.math.BigDecimal;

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
	
	private final StockItemValidator validator = new StockItemValidator();
	
	@Autowired
	private StockItemDAO dao;
	
	private Drug drug;
	
	private Concept concept;
	
	@BeforeEach
	public void setup() {
		drug = Context.getConceptService().getDrug(3);
		concept = Context.getConceptService().getConcept(5497);
	}
	
	@Test
	public void validate_shouldAcceptANewStockItemForADrugThatHasNone() {
		assertFalse(validate(newStockItem(drug, drug.getConcept())).hasErrors());
	}
	
	@Test
	public void validate_shouldRejectAStockItemWithNeitherDrugNorConcept() {
		assertEquals("stockmanagement.stockitem.drugorconceptrequired",
		    validate(newStockItem(null, null)).getFieldError("drug").getCode());
	}
	
	@Test
	public void validate_shouldRejectANewStockItemForADrugThatAlreadyHasOne() {
		StockItem existing = newStockItem(drug, drug.getConcept());
		existing.setVoided(true);
		dao.saveStockItem(existing);
		
		assertEquals("stockmanagement.stockitem.drugexists",
		    validate(newStockItem(drug, drug.getConcept())).getFieldError("drug").getCode());
	}
	
	@Test
	public void validate_shouldRejectANewStockItemForAConceptThatAlreadyHasOneWithoutADrug() {
		dao.saveStockItem(newStockItem(null, concept));
		
		assertEquals("stockmanagement.stockitem.conceptexists",
		    validate(newStockItem(null, concept)).getFieldError("concept").getCode());
	}
	
	@Test
	public void validate_shouldAcceptANewStockItemForTheConceptOfADrugThatHasAStockItem() {
		dao.saveStockItem(newStockItem(drug, drug.getConcept()));
		
		assertFalse(validate(newStockItem(null, drug.getConcept())).hasErrors());
	}
	
	@Test
	public void validate_shouldAcceptAStockItemThatIsAlreadySaved() {
		StockItem saved = dao.saveStockItem(newStockItem(drug, drug.getConcept()));
		
		assertFalse(validate(saved).hasErrors());
	}
	
	@Test
	public void validate_shouldRejectPackagingUnitsOfAnotherStockItem() {
		StockItem stockItem = dao.saveStockItem(newStockItem(drug, drug.getConcept()));
		StockItemPackagingUOM unitOfAnotherItem = new StockItemPackagingUOM();
		unitOfAnotherItem.setStockItem(dao.saveStockItem(newStockItem(null, concept)));
		unitOfAnotherItem.setPackagingUom(concept);
		unitOfAnotherItem.setFactor(BigDecimal.ONE);
		dao.saveStockItemPackagingUOM(unitOfAnotherItem);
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

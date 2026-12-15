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

import lombok.NonNull;
import org.openmrs.annotation.Handler;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.db.StockItemDAO;
import org.openmrs.module.stockmanagement.api.model.StockItem;
import org.openmrs.module.stockmanagement.api.model.StockItemPackagingUOM;
import org.openmrs.module.stockmanagement.api.search.StockItemSearch;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

/**
 * Runs whenever a stock item is saved through the service.
 */
@Handler(supports = StockItem.class, order = 50)
public class StockItemValidator implements Validator {
	
	@Override
	public boolean supports(@NonNull Class<?> clazz) {
		return StockItem.class.isAssignableFrom(clazz);
	}
	
	@Override
	public void validate(@NonNull Object target, @NonNull Errors errors) {
		StockItem stockItem = (StockItem) target;
		if (stockItem.getDrug() == null && stockItem.getConcept() == null) {
			errors.rejectValue("drug", "stockmanagement.stockitem.drugorconceptrequired");
			return;
		}
		
		if (stockItem.getId() == null) {
			rejectIfAnotherStockItemExists(stockItem, errors);
		}
		
		rejectIfOfAnotherStockItem(stockItem, stockItem.getPurchasePriceUoM(), "purchasePriceUoM",
		    "stockmanagement.stockitem.purchasepriceuomnotrelatedtostockitem", errors);
		rejectIfOfAnotherStockItem(stockItem, stockItem.getReorderLevelUOM(), "reorderLevelUOM",
		    "stockmanagement.stockitem.reorderleveluomnotrelatedtostockitem", errors);
		rejectIfOfAnotherStockItem(stockItem, stockItem.getDispensingUnitPackagingUoM(), "dispensingUnitPackagingUoM",
		    "stockmanagement.stockitem.dispensingunituomnotrelatedtostockitem", errors);
		rejectIfOfAnotherStockItem(stockItem, stockItem.getDefaultStockOperationsUoM(), "defaultStockOperationsUoM",
		    "stockmanagement.stockitem.defaultstockoperationsuomnotrelatedtostockitem", errors);
	}
	
	// A drug has one stock item, and so does a concept that is stocked without a drug. Voided stock
	// items count, as they still hold the drug or concept. Reads through the DAO, so that saving
	// needs no more than the privilege to save.
	private void rejectIfAnotherStockItemExists(StockItem stockItem, Errors errors) {
		StockItemDAO dao = Context.getRegisteredComponent("stockmanagement.StockItemDAO", StockItemDAO.class);
		if (stockItem.getDrug() != null) {
			if (dao.countStockItems(StockItemSearch.builder().drug(stockItem.getDrug()).includeVoided(true).build()) > 0) {
				errors.rejectValue("drug", "stockmanagement.stockitem.drugexists");
			}
		} else if (dao.countStockItems(
		    StockItemSearch.builder().concept(stockItem.getConcept()).isDrug(false).includeVoided(true).build()) > 0) {
			errors.rejectValue("concept", "stockmanagement.stockitem.conceptexists");
		}
	}
	
	private void rejectIfOfAnotherStockItem(StockItem stockItem, StockItemPackagingUOM unit, String field, String code,
	        Errors errors) {
		if (unit != null && !stockItem.equals(unit.getStockItem())) {
			errors.rejectValue(field, code);
		}
	}
}

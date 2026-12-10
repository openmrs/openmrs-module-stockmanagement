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

import java.util.List;

import lombok.NonNull;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockSourceSearch;

public interface StockSourceDAO {
	
	/**
	 * @return the stock source, or null when there is none with this id
	 */
	StockSource getStockSource(@NonNull Integer id);
	
	/**
	 * @return the stock source, or null when there is none with this uuid
	 */
	StockSource getStockSourceByUuid(@NonNull String uuid);
	
	/**
	 * @return the matching stock sources ordered by name
	 */
	List<StockSource> getStockSources(@NonNull StockSourceSearch search);
	
	StockSource saveStockSource(@NonNull StockSource stockSource);
}

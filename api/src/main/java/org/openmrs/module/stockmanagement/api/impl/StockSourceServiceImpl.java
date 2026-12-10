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

import java.util.List;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.openmrs.api.context.Context;
import org.openmrs.api.impl.BaseOpenmrsService;
import org.openmrs.module.stockmanagement.api.StockManagementService;
import org.openmrs.module.stockmanagement.api.StockSourceService;
import org.openmrs.module.stockmanagement.api.db.StockSourceDAO;
import org.openmrs.module.stockmanagement.api.model.Party;
import org.openmrs.module.stockmanagement.api.model.StockSource;
import org.openmrs.module.stockmanagement.api.search.StockSourceSearch;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@RequiredArgsConstructor
public class StockSourceServiceImpl extends BaseOpenmrsService implements StockSourceService {
	
	private final StockSourceDAO dao;
	
	private final StockManagementService stockManagementService;
	
	@Override
	@Transactional(readOnly = true)
	public StockSource getStockSource(Integer id) {
		return id == null ? null : dao.getStockSource(id);
	}
	
	@Override
	@Transactional(readOnly = true)
	public StockSource getStockSourceByUuid(String uuid) {
		return uuid == null ? null : dao.getStockSourceByUuid(uuid);
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<StockSource> getStockSources(@NonNull StockSourceSearch search) {
		return dao.getStockSources(search);
	}
	
	@Override
	public StockSource saveStockSource(@NonNull StockSource stockSource) {
		StockSource saved = dao.saveStockSource(stockSource);
		if (stockManagementService.getPartyByStockSource(saved) == null) {
			Party party = new Party();
			party.setStockSource(saved);
			stockManagementService.saveParty(party);
		}
		return saved;
	}
	
	@Override
	public StockSource voidStockSource(@NonNull StockSource stockSource, String reason) {
		return Context.getService(StockSourceService.class).saveStockSource(stockSource);
	}
}

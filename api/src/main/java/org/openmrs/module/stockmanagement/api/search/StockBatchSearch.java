/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.search;

import java.util.Collection;

import lombok.Builder;
import lombok.Data;
import org.openmrs.Location;
import org.openmrs.module.stockmanagement.api.model.StockItem;

/**
 * What to look for when searching stock batches. A criterion that is left out is not applied, and
 * an empty collection matches nothing.
 */
@Data
@Builder
public class StockBatchSearch {
	
	private StockItem stockItem;
	
	private Collection<Integer> stockBatchIds;
	
	/**
	 * Leaves out batches that expired before today or expire at the very start of today. Batches with
	 * no expiry date are kept.
	 */
	private boolean excludeExpired;
	
	/**
	 * Matches only batches that have stock transactions at this location.
	 */
	private Location location;
	
	/**
	 * Leaves out batches with no stock left at {@link #location}. Ignored when no location is given.
	 */
	private boolean excludeEmptyStock;
	
	private boolean includeVoided;
}

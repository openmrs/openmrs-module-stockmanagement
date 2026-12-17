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

/**
 * What to look for when searching the packaging units of stock items. A criterion that is left out
 * is not applied, and an empty collection matches nothing.
 */
@Data
@Builder
public class StockItemPackagingUOMSearch {
	
	private Collection<String> uuids;
	
	private Collection<Integer> stockItemIds;
	
	private Collection<String> stockItemUuids;
	
	private boolean includeVoided;
}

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

import lombok.Builder;
import lombok.Data;
import org.openmrs.Concept;

/**
 * What to look for when searching stock sources. A criterion that is left out is not applied.
 */
@Data
@Builder
public class StockSourceSearch {
	
	/**
	 * Matches stock sources whose name or acronym starts with this text, ignoring case.
	 */
	private String query;
	
	private Concept sourceType;
	
	private boolean includeVoided;
}

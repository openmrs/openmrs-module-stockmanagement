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
import org.openmrs.Concept;
import org.openmrs.Drug;

/**
 * What to look for when searching stock items. A criterion that is left out is not applied, and an
 * empty collection matches nothing.
 */
@Data
@Builder(toBuilder = true)
public class StockItemSearch {
	
	/**
	 * Text to look for in the common name or acronym of a stock item, or in the name of its drug or
	 * concept; {@link #isDrug} limits which. The service turns it into {@link #stockItemIds},
	 * {@link #drugs} and {@link #concepts}, so it cannot be combined with them.
	 */
	private String query;
	
	private Collection<String> uuids;
	
	private Drug drug;
	
	private Concept concept;
	
	/**
	 * True matches stock items of a drug, false matches stock items of a concept alone.
	 */
	private Boolean isDrug;
	
	private Concept category;
	
	/**
	 * Together with {@link #drugs} and {@link #concepts}, matches stock items that have one of these
	 * ids, one of those drugs or one of those concepts.
	 */
	private Collection<Integer> stockItemIds;
	
	private Collection<Drug> drugs;
	
	private Collection<Concept> concepts;
	
	private boolean includeVoided;
}

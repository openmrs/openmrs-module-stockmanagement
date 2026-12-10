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

import org.apache.commons.lang.StringUtils;
import org.openmrs.Location;
import org.openmrs.User;
import org.openmrs.api.context.Context;
import org.openmrs.module.stockmanagement.api.ModuleConstants;
import org.openmrs.module.stockmanagement.api.Privileges;
import org.openmrs.module.stockmanagement.api.StockManagementService;
import org.openmrs.module.stockmanagement.api.StockOperationTypeProcessor;
import org.openmrs.module.stockmanagement.api.UserRoleScopeService;
import java.util.function.BiConsumer;
import org.openmrs.module.stockmanagement.api.dto.StockOperationAction;
import org.openmrs.module.stockmanagement.api.model.LocationType;
import org.openmrs.module.stockmanagement.api.model.ReservedTransaction;
import org.openmrs.module.stockmanagement.api.model.StockItemTransaction;
import org.openmrs.module.stockmanagement.api.model.StockOperation;
import org.openmrs.module.stockmanagement.api.model.StockOperationType;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

public abstract class StockOperationTypeProcessorBase implements StockOperationTypeProcessor {
	
	protected StockOperationType stockOperationType;
	
	public StockOperationTypeProcessorBase(StockOperationType stockOperationType) {
		this.stockOperationType = stockOperationType;
	}
	
	@Override
	public boolean userCanProcess(User currentUser, Location location) {
		return userCanProcess(currentUser, location, Privileges.TASK_STOCKMANAGEMENT_STOCKOPERATIONS_MUTATE);
	}
	
	@Override
	public boolean userCanProcess(User user, Location location, String privilege) {
		User authenticatedUser = Context.getAuthenticatedUser();
		UserRoleScopeService userRoleScopeService = Context.getService(UserRoleScopeService.class);
		if (user != null && authenticatedUser != null && !user.equals(authenticatedUser)) {
			return userRoleScopeService.userHasStockManagementPrivilege(user, location, this.stockOperationType, privilege);
		}
		return userRoleScopeService.currentUserHasStockManagementPrivilege(location, this.stockOperationType, privilege);
	}
	
	@Override
	public LocationType getSourceType() {
		return LocationType.Location;
	}
	
	@Override
	public LocationType getDestinationType() {
		return null;
	}
	
	@Override
	public boolean getHasSource() {
		return getSourceType() != null;
	}
	
	@Override
	public boolean getHasDestination() {
		return getDestinationType() != null;
	}
	
	@Override
	public List<String> getSourceLocationTags() {
		return getLocationTagNames("sourceLocationTags");
	}
	
	@Override
	public List<String> getDestinationLocationTags() {
		return getLocationTagNames("destinationLocationTags");
	}
	
	// reads the global property stockmanagement.<operation type>.<setting>
	private List<String> getLocationTagNames(String setting) {
		String value = Context.getAdministrationService()
		        .getGlobalProperty(ModuleConstants.MODULE_ID + "." + stockOperationType.getOperationType() + "." + setting);
		if (StringUtils.isBlank(value)) {
			return Collections.emptyList();
		}
		return Arrays.stream(value.split(",")).map(String::trim).filter(StringUtils::isNotBlank)
		        .collect(Collectors.toList());
	}
	
	@Override
	public boolean getAvailableWhenReserved() {
		return true;
	}
	
	@Override
	public boolean getAllowExpiredBatchNumbers() {
		return false;
	}
	
	@Override
	public boolean getAllowBatchInfoUpdate() {
		return false;
	}
	
	@Override
	public boolean notifiesOn(StockOperationAction.Action action) {
		return false;
	}
	
	@Override
	public boolean requiresReason() {
		return false;
	}
	
	@Override
	public boolean requiresBatchUuid() {
		return true;
	}
	
	@Override
	public boolean requiresActualBatchInformation() {
		return false;
	}
	
	@Override
	public boolean requiresDispatchAcknowledgement() {
		return false;
	}
	
	@Override
	public boolean isQuantityOptional() {
		return false;
	}
	
	@Override
	public boolean canBeRelatedToRequisition() {
		return false;
	}
	
	@Override
	public boolean canCapturePurchasePrice() {
		return false;
	}
	
	protected Set<StockItemTransaction> executeCopyReserved(StockOperation operation,
	        BiConsumer<ReservedTransaction, StockItemTransaction> action) {
		Set<StockItemTransaction> transactions = new TreeSet<StockItemTransaction>();
		// Loop through the reserved transactions
		for (ReservedTransaction inTransit : operation.getReservedTransactions()) {
			// Create a new operation transaction as a copy of the reserved
			// transaction
			StockItemTransaction tx = new StockItemTransaction(inTransit);
			
			// Apply the action
			action.accept(inTransit, tx);
			
			// Add the operation transaction to the operation
			operation.addStockItemTransaction(tx);
			
			// Add the operation transaction to the copied transaction list
			transactions.add(tx);
		}
		
		return transactions;
	}
	
	protected Set<StockItemTransaction> executeCopyReservedAndClear(StockOperation operation,
	        BiConsumer<ReservedTransaction, StockItemTransaction> action) {
		Set<StockItemTransaction> result = executeCopyReserved(operation, action);
		// Clear out the transactions for the operation
		clearReservedTransactions(operation);
		
		return result;
	}
	
	protected void clearReservedTransactions(StockOperation operation) {
		Context.getService(StockManagementService.class).deleteReservedTransations(operation.getId());
		operation.getReservedTransactions().clear();
		
	}
}

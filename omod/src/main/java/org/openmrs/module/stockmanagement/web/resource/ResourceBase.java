/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.web.resource;

import org.openmrs.api.ValidationException;
import org.openmrs.api.context.Context;
import org.openmrs.api.context.UserContext;
import org.openmrs.module.stockmanagement.api.StockItemService;
import org.openmrs.module.stockmanagement.api.StockManagementService;
import org.openmrs.module.stockmanagement.api.UserRoleScopeService;
import org.openmrs.module.stockmanagement.api.dto.Result;
import org.openmrs.module.stockmanagement.api.utils.StockItemDTOConverter;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.resource.impl.AlreadyPaged;
import org.openmrs.module.webservices.rest.web.resource.impl.DelegatingCrudResource;
import org.openmrs.module.webservices.rest.web.response.IllegalRequestException;
import org.springframework.validation.Errors;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Validator;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public abstract class ResourceBase<T> extends DelegatingCrudResource<T> {
	
	private StockManagementService stockManagementService;
	
	private UserRoleScopeService userRoleScopeService;
	
	private StockItemService stockItemService;
	
	protected StockManagementService getStockManagementService() {
		if (stockManagementService == null) {
			stockManagementService = Context.getService(StockManagementService.class);
		}
		return stockManagementService;
	}
	
	/**
	 * Exposes the service for tests; production code resolves it lazily from the context.
	 */
	protected void setStockManagementService(StockManagementService stockManagementService) {
		this.stockManagementService = stockManagementService;
	}
	
	protected UserRoleScopeService getUserRoleScopeService() {
		if (userRoleScopeService == null) {
			userRoleScopeService = Context.getService(UserRoleScopeService.class);
		}
		return userRoleScopeService;
	}
	
	/**
	 * Exposes the user role scope service for tests; production code resolves it lazily from the
	 * context.
	 */
	protected void setUserRoleScopeService(UserRoleScopeService userRoleScopeService) {
		this.userRoleScopeService = userRoleScopeService;
	}
	
	protected StockItemService getStockItemService() {
		if (stockItemService == null) {
			stockItemService = Context.getService(StockItemService.class);
		}
		return stockItemService;
	}
	
	/**
	 * Exposes the service for tests; production code resolves it lazily from the context.
	 */
	protected void setStockItemService(StockItemService stockItemService) {
		this.stockItemService = stockItemService;
	}
	
	protected StockItemDTOConverter getStockItemDTOConverter() {
		return new StockItemDTOConverter(getStockManagementService()::getConceptNames);
	}
	
	protected void forbidden() {
		throw new RestClientException("403: Forbidden");
	}
	
	protected void notFound() {
		throw new RestClientException("404: Forbidden");
	}
	
	protected void invalidRequest(String messageKey, Object... args) {
		if (args != null && args.length > 0)
			throw new RestClientException(String.format(Context.getMessageSourceService().getMessage(messageKey), args));
		else
			throw new RestClientException(Context.getMessageSourceService().getMessage(messageKey));
	}
	
	/**
	 * Runs a DTO validator explicitly: webservices.rest 3.2+ removed the ValidateUtil.validate call
	 * from DelegatingCrudResource.create, so the @Handler validators no longer run on REST saves.
	 * ValidateUtil.validate would still find these validators, but it is skipped when the global
	 * validation.disable property is set, which would also switch off StockOperationDTOValidator's
	 * atLocationUuid derivation; calling the validator directly keeps both independent of it. Throws
	 * core's ValidationException carrying the field-keyed errors when it rejects the delegate, so
	 * webservices.rest 3.2+ answers with the same field-keyed 400 as 3.1 and earlier.
	 */
	protected void validateDelegate(Validator validator, Object delegate, String objectName) {
		Errors errors = new BeanPropertyBindingResult(delegate, objectName);
		validator.validate(delegate, errors);
		if (errors.hasErrors()) {
			// the module's validators pass the human-readable text as the error code, so fall back
			// to it when no default message was resolved
			String message = errors.getAllErrors().stream()
			        .map(error -> error.getDefaultMessage() != null ? error.getDefaultMessage() : error.getCode())
			        .map(message1 -> message1 == null ? "Invalid request" : message1).collect(Collectors.joining(", "));
			throw new ValidationException(message, errors);
		}
	}
	
	/**
	 * Returns the exception's message, falling back to the given default when it is null or blank so
	 * that REST error responses never carry a null message.
	 */
	protected String safeMessage(Throwable exception, String defaultMessage) {
		if (exception == null)
			return defaultMessage;
		String message = exception.getMessage();
		if (message == null || message.trim().isEmpty())
			return defaultMessage;
		return message;
	}
	
	protected void requirePriviledge(String priviledge) {
		UserContext userContext = Context.getUserContext();
		if (!userContext.hasPrivilege(priviledge))
			forbidden();
	}
	
	protected String nullIfEmpty(String string) {
		if (string == null)
			return null;
		string = string.trim();
		if (string.isEmpty())
			return null;
		return string;
	}
	
	protected <E> AlreadyPaged<E> emptyResult(RequestContext context) {
		return new AlreadyPaged<E>(context, new ArrayList<E>(), false);
	}
	
	protected <E> AlreadyPaged<E> toAlreadyPaged(Result<E> result, RequestContext context) {
		return new AlreadyPaged<E>(context, result.getData(), result.hasMoreResults(), result.getTotalRecordCount());
	}
	
	/**
	 * @param page the rows of the requested page
	 * @param totalCount the number of rows over all pages
	 */
	protected <E> AlreadyPaged<E> toAlreadyPaged(List<E> page, long totalCount, RequestContext context) {
		return new AlreadyPaged<>(context, page, (context.getStartIndex() + 1L) * context.getLimit() < totalCount,
		        totalCount);
	}
	
	/**
	 * The module's resources read startIndex as a page number, not a row offset, so the first row is
	 * startIndex * limit.
	 */
	protected int getFirstResult(RequestContext context) {
		return context.getStartIndex() * context.getLimit();
	}
	
	protected IllegalRequestException badRequest(String messageKey) {
		return new IllegalRequestException(Context.getMessageSourceService().getMessage(messageKey));
	}
	
	protected <E> AlreadyPaged<E> toAlreadyPaged(List<E> result, RequestContext context) {
		return new AlreadyPaged<E>(context, result, false, (long) result.size());
	}
	
}

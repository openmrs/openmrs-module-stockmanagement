/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.stockmanagement.api.model;

import org.openmrs.Role;
import org.openmrs.User;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import java.io.Serializable;
import java.util.Date;

/**
 * The persistent class for the stockmgmt_user_role_scope_operation_type database table.
 */
@Entity(name = "stockmanagement.UserRoleScopeOperationType")
@Table(name = "stockmgmt_user_role_scope_operation_type")
public class UserRoleScopeOperationType extends org.openmrs.BaseChangeableOpenmrsData implements Serializable {
	
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "user_role_scope_operation_type_id")
	private Integer id;
	
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_role_scope_id")
	private UserRoleScope userRoleScope;
	
	@Enumerated(EnumType.STRING)
	@Column(name = "operation_type", nullable = false, length = 50)
	private StockOperationType stockOperationType;
	
	public UserRoleScopeOperationType() {
	}
	
	public Integer getId() {
		return this.id;
	}
	
	public void setId(Integer id) {
		this.id = id;
	}
	
	public UserRoleScope getUserRoleScope() {
		return userRoleScope;
	}
	
	public void setUserRoleScope(UserRoleScope userRoleScope) {
		this.userRoleScope = userRoleScope;
	}
	
	public StockOperationType getStockOperationType() {
		return stockOperationType;
	}
	
	public void setStockOperationType(StockOperationType stockOperationType) {
		this.stockOperationType = stockOperationType;
	}
}

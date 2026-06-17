/*
 * Copyright 2016-2017 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.samples.petclinic.rest.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.samples.petclinic.rest.advice.ExceptionControllerAdvice;
import org.springframework.samples.petclinic.rest.controller.v1.PetRestControllerV1;
import org.springframework.samples.petclinic.rest.controller.v1.PetTypeRestControllerV1;
import org.springframework.samples.petclinic.rest.controller.v1.SpecialtyRestControllerV1;
import org.springframework.samples.petclinic.rest.controller.v1.VisitRestControllerV1;
import org.springframework.samples.petclinic.rest.controller.v2.OwnerRestControllerV2;
import org.springframework.samples.petclinic.rest.controller.v2.PetRestControllerV2;
import org.springframework.samples.petclinic.service.ClinicService;
import org.springframework.samples.petclinic.service.clinicService.ApplicationTestConfig;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Negative-authorization tests for the remaining {@code @PreAuthorize}-guarded controllers (pets, visits,
 * pettypes, specialties, and the v2 paginated owner/pet endpoints). Each verifies that an authenticated user
 * holding a role the endpoint does NOT permit receives {@code 403 Forbidden} (not 500) — see spec SEC-001.
 * The denial is raised by method security before the controller body runs, so no service stubbing is needed.
 */
@SpringBootTest
@ContextConfiguration(classes = ApplicationTestConfig.class)
@WebAppConfiguration
class RemainingControllersAuthorizationTest {

	private static final String ACCESS_DENIED_DETAIL = "You do not have permission to perform this operation";

	@Autowired
	private PetRestControllerV1 petRestControllerV1;

	@Autowired
	private VisitRestControllerV1 visitRestControllerV1;

	@Autowired
	private PetTypeRestControllerV1 petTypeRestControllerV1;

	@Autowired
	private SpecialtyRestControllerV1 specialtyRestControllerV1;

	@Autowired
	private OwnerRestControllerV2 ownerRestControllerV2;

	@Autowired
	private PetRestControllerV2 petRestControllerV2;

	@MockitoBean
	private ClinicService clinicService;

	private MockMvc mockMvc(Object controller) {
		return MockMvcBuilders.standaloneSetup(controller)
			.setControllerAdvice(new ExceptionControllerAdvice())
			.build();
	}

	private void expectForbidden(Object controller, RequestBuilder request) throws Exception {
		mockMvc(controller).perform(request)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.detail").value(ACCESS_DENIED_DETAIL));
	}

	@Test
	@WithMockUser(roles = "VET_ADMIN") // pet endpoints require OWNER_ADMIN
	void getPetWithWrongRoleIsForbidden() throws Exception {
		expectForbidden(petRestControllerV1, get("/api/pets/3").accept(MediaType.APPLICATION_JSON_VALUE));
	}

	@Test
	@WithMockUser(roles = "VET_ADMIN") // visit endpoints require OWNER_ADMIN
	void getVisitWithWrongRoleIsForbidden() throws Exception {
		expectForbidden(visitRestControllerV1, get("/api/visits/2").accept(MediaType.APPLICATION_JSON_VALUE));
	}

	@Test
	@WithMockUser(roles = "ADMIN") // pettype reads require OWNER_ADMIN or VET_ADMIN
	void getPetTypeWithWrongRoleIsForbidden() throws Exception {
		expectForbidden(petTypeRestControllerV1, get("/api/pettypes/1").accept(MediaType.APPLICATION_JSON_VALUE));
	}

	@Test
	@WithMockUser(roles = "OWNER_ADMIN") // specialty endpoints require VET_ADMIN
	void getSpecialtyWithWrongRoleIsForbidden() throws Exception {
		expectForbidden(specialtyRestControllerV1, get("/api/specialties/1").accept(MediaType.APPLICATION_JSON_VALUE));
	}

	@Test
	@WithMockUser(roles = "VET_ADMIN") // v2 owner endpoints require OWNER_ADMIN
	void listOwnersPageWithWrongRoleIsForbidden() throws Exception {
		expectForbidden(ownerRestControllerV2,
				get("/api/v2/owners?page=0&size=2").accept(MediaType.APPLICATION_JSON_VALUE));
	}

	@Test
	@WithMockUser(roles = "VET_ADMIN") // v2 pet endpoints require OWNER_ADMIN
	void listPetsPageWithWrongRoleIsForbidden() throws Exception {
		expectForbidden(petRestControllerV2,
				get("/api/v2/pets?page=0&size=5").accept(MediaType.APPLICATION_JSON_VALUE));
	}
}

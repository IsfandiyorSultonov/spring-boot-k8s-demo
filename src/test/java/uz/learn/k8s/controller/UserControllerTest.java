package uz.learn.k8s.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import uz.learn.k8s.dto.request.UserRequest;
import uz.learn.k8s.dto.response.UserResponse;
import uz.learn.k8s.exception.UserNotFoundException;
import uz.learn.k8s.service.UserService;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
class UserControllerTest {

    private static final UUID ALICE_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID BOB_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID UNKNOWN_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");

    @Autowired
    private MockMvc mockMvc;

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
    }

    @MockitoBean
    private UserService userService;

    @Test
    @DisplayName("POST /api/v1/users returns 201 with a Location header when the request is valid")
    void shouldReturnCreatedWithLocationHeader_whenUserRequestIsValid() throws Exception {
        // given
        UserRequest request = buildUserRequest("Alice", "alice@example.com");
        UserResponse response = buildUserResponse(ALICE_ID, "Alice", "alice@example.com");
        given(userService.create(request)).willReturn(response);

        // when
        ResultActions resultActions = mockMvc.perform(post("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));

        // then
        resultActions.andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/v1/users/" + ALICE_ID)))
                .andExpect(jsonPath("$.id").value(ALICE_ID.toString()))
                .andExpect(jsonPath("$.name").value("Alice"))
                .andExpect(jsonPath("$.email").value("alice@example.com"));
    }

    @Test
    @DisplayName("POST /api/v1/users returns 400 when the name is blank")
    void shouldReturnBadRequest_whenNameIsBlank() throws Exception {
        // given
        UserRequest request = buildUserRequest("", "alice@example.com");

        // when
        ResultActions resultActions = mockMvc.perform(post("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));

        // then
        resultActions.andExpect(status().isBadRequest());
        then(userService).should(never()).create(any());
    }

    @Test
    @DisplayName("POST /api/v1/users returns 400 when the email is not a valid email address")
    void shouldReturnBadRequest_whenEmailIsInvalid() throws Exception {
        // given
        UserRequest request = buildUserRequest("Alice", "not-an-email");

        // when
        ResultActions resultActions = mockMvc.perform(post("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));

        // then
        resultActions.andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/users/{id} returns the user when it exists")
    void shouldReturnUser_whenUserExists() throws Exception {
        // given
        UserResponse response = buildUserResponse(ALICE_ID, "Alice", "alice@example.com");
        given(userService.findById(ALICE_ID)).willReturn(response);

        // when
        ResultActions resultActions = mockMvc.perform(get("/api/v1/users/{id}", ALICE_ID));

        // then
        resultActions.andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ALICE_ID.toString()))
                .andExpect(jsonPath("$.name").value("Alice"))
                .andExpect(jsonPath("$.email").value("alice@example.com"));
    }

    @Test
    @DisplayName("GET /api/v1/users/{id} returns 400 when the id path variable is not a valid UUID")
    void shouldReturnBadRequest_whenIdPathVariableIsNotAValidUuid() throws Exception {
        // when
        ResultActions resultActions = mockMvc.perform(get("/api/v1/users/{id}", "not-a-uuid"));

        // then
        resultActions.andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/users/{id} returns 404 when the user does not exist")
    void shouldReturnNotFound_whenUserDoesNotExist() throws Exception {
        // given
        given(userService.findById(UNKNOWN_ID)).willThrow(new UserNotFoundException(UNKNOWN_ID));

        // when
        ResultActions resultActions = mockMvc.perform(get("/api/v1/users/{id}", UNKNOWN_ID));

        // then
        resultActions.andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/users returns every user")
    void shouldReturnAllUsers_whenUsersExist() throws Exception {
        // given
        UserResponse firstResponse = buildUserResponse(ALICE_ID, "Alice", "alice@example.com");
        UserResponse secondResponse = buildUserResponse(BOB_ID, "Bob", "bob@example.com");
        given(userService.findAll()).willReturn(List.of(firstResponse, secondResponse));

        // when
        ResultActions resultActions = mockMvc.perform(get("/api/v1/users"));

        // then
        resultActions.andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(ALICE_ID.toString()))
                .andExpect(jsonPath("$[1].id").value(BOB_ID.toString()));
    }

    @Test
    @DisplayName("PUT /api/v1/users/{id} returns the updated user when the request is valid")
    void shouldReturnUpdatedUser_whenUpdateRequestIsValid() throws Exception {
        // given
        UserRequest request = buildUserRequest("Alice Updated", "alice.updated@example.com");
        UserResponse response = buildUserResponse(ALICE_ID, "Alice Updated", "alice.updated@example.com");
        given(userService.update(ALICE_ID, request)).willReturn(response);

        // when
        ResultActions resultActions = mockMvc.perform(put("/api/v1/users/{id}", ALICE_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));

        // then
        resultActions.andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Updated"))
                .andExpect(jsonPath("$.email").value("alice.updated@example.com"));
    }

    @Test
    @DisplayName("DELETE /api/v1/users/{id} returns 204 when the user is deleted")
    void shouldReturnNoContent_whenUserIsDeleted() throws Exception {
        // when
        ResultActions resultActions = mockMvc.perform(delete("/api/v1/users/{id}", ALICE_ID));

        // then
        resultActions.andExpect(status().isNoContent());
        then(userService).should().delete(ALICE_ID);
    }

    private UserRequest buildUserRequest(String name, String email) {
        return new UserRequest(name, email);
    }

    private UserResponse buildUserResponse(UUID id, String name, String email) {
        return new UserResponse(id, name, email, null);
    }
}

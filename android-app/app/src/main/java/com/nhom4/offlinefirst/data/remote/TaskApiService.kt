package com.nhom4.offlinefirst.data.remote

import com.nhom4.offlinefirst.data.remote.dto.CreateTaskRequestDto
import com.nhom4.offlinefirst.data.remote.dto.DeleteResponseDto
import com.nhom4.offlinefirst.data.remote.dto.TaskDto
import com.nhom4.offlinefirst.data.remote.dto.TaskListResponseDto
import com.nhom4.offlinefirst.data.remote.dto.UpdateTaskRequestDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface TaskApiService {
    @GET("api/tasks")
    suspend fun getTasks(): TaskListResponseDto

    @POST("api/tasks")
    suspend fun createTask(@Body request: CreateTaskRequestDto): TaskDto

    @PUT("api/tasks/{id}")
    suspend fun updateTask(
        @Path("id") id: String,
        @Body request: UpdateTaskRequestDto,
    ): TaskDto

    @DELETE("api/tasks/{id}")
    suspend fun deleteTask(@Path("id") id: String): DeleteResponseDto
}

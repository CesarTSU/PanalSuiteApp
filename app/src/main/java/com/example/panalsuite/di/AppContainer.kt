
package com.example.panalsuite.di

import android.content.Context
import androidx.room.Room
import com.example.panalsuite.data.fake.FakeTicketDataSource
import com.example.panalsuite.data.local.PanalDatabase
import com.example.panalsuite.data.remote.ApiClient
import com.example.panalsuite.data.repository.RemoteAuthRepository
import com.example.panalsuite.data.repository.RemoteUserAdminRepository
import com.example.panalsuite.data.repository.TicketRepositoryImpl
import com.example.panalsuite.domain.repository.AuthRepository
import com.example.panalsuite.domain.repository.TicketRepository
import com.example.panalsuite.domain.repository.UserAdminRepository

class AppContainer(context: Context) {

    private val database = Room.databaseBuilder(
        context.applicationContext,
        PanalDatabase::class.java,
        "panalsuite.db"
    ).fallbackToDestructiveMigration(
        dropAllTables = true
    ).build()

    private val remoteAuth = RemoteAuthRepository(ApiClient.users)

    val authRepository: AuthRepository = remoteAuth

    val ticketRepository: TicketRepository =
        TicketRepositoryImpl(
            database.ticketDao(),
            FakeTicketDataSource(),
            authRepository
        )

    val userAdminRepository: UserAdminRepository =
        RemoteUserAdminRepository(
            ApiClient.users,
            remoteAuth
        )
}

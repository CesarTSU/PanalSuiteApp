package com.example.panalsuite.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Serializable
data class HolidayDto(
    val date: String,
    val name: String,
    val nationalHoliday: Boolean = false,
    val holidayTypes: List<String> = emptyList()
)

interface HolidayApiService {
    @GET("Holidays/CL/{year}")
    suspend fun holidays(@Path("year") year: Int): List<HolidayDto>
}

class HolidayRepository(
    private val api: HolidayApiService = ApiClient
        .create("https://nagerholidays.com/api/v4/")
        .create(HolidayApiService::class.java)
) {
    suspend fun upcoming(): List<HolidayDto> {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        formatter.timeZone = TimeZone.getTimeZone("America/Santiago")
        val today = formatter.format(Date())
        val year = today.substring(0, 4).toInt()
        fun relevant(list: List<HolidayDto>) = list.filter {
            it.nationalHoliday && "Public" in it.holidayTypes && it.date >= today
        }
        val current = relevant(api.holidays(year))
        val all = if (current.size < 3) current + relevant(api.holidays(year + 1)) else current
        return all.distinctBy { it.date to it.name }.sortedBy { it.date }.take(3)
    }
}

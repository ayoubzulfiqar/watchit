package com.ayoubzulfiqar.watchit.di

import com.ayoubzulfiqar.watchit.data.repository.HistoryRepository
import com.ayoubzulfiqar.watchit.data.repository.SiteRepository
import org.koin.dsl.module

val appModule = module {
    single { SiteRepository() }
    single { HistoryRepository() }
}

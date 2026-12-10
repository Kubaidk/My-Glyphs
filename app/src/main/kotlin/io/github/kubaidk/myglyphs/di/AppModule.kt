package io.github.kubaidk.myglyphs.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.kubaidk.myglyphs.library.ContentResolverDocumentIo
import io.github.kubaidk.myglyphs.library.DocumentIo
import io.github.kubaidk.myglyphs.rules.AppCatalog
import io.github.kubaidk.myglyphs.rules.NotificationAccess
import io.github.kubaidk.myglyphs.rules.PackageManagerAppCatalog
import io.github.kubaidk.myglyphs.rules.SystemNotificationAccess

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    abstract fun bindDocumentIo(impl: ContentResolverDocumentIo): DocumentIo

    @Binds
    abstract fun bindNotificationAccess(impl: SystemNotificationAccess): NotificationAccess

    @Binds
    abstract fun bindAppCatalog(impl: PackageManagerAppCatalog): AppCatalog
}

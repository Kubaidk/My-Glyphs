package io.github.kubaidk.myglyphs.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.kubaidk.myglyphs.library.ContentResolverDocumentIo
import io.github.kubaidk.myglyphs.library.DocumentIo

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    abstract fun bindDocumentIo(impl: ContentResolverDocumentIo): DocumentIo
}

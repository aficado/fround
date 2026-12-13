package com.example.musicapp.domain.model

/**
 * Modelo de dominio puro de una playlist de usuario.
 *
 * Kotlin puro: sin imports de `android.*`, `androidx.*` ni `media3.*`.
 * La capa [com.example.musicapp.data.local] se encarga de mapear desde sus
 * entidades Room (`PlaylistWithCount` / `PlaylistEntity`).
 *
 * Regla de producto: NO existe un sistema/tabla de Favoritos separado; una
 * playlist cumple esa función.
 */
data class Playlist(
    val id: Long,
    val name: String,
    val songCount: Int = 0,
    val createdAtMs: Long = 0L
)

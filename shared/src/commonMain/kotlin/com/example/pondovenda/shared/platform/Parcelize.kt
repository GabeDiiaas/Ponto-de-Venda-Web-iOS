package com.example.pondovenda.shared.platform

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class Parcelize

expect interface Parcelable

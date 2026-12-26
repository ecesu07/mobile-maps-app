package com.ege.sehirrehberi.util

import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.annotation.IdRes
import androidx.core.os.bundleOf
import androidx.core.view.doOnPreDraw
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.navigation.fragment.findNavController
import androidx.transition.Fade
import com.ege.sehirrehberi.R
import com.google.android.material.shape.ShapeAppearanceModel
import com.google.android.material.transition.Hold
import com.google.android.material.transition.MaterialContainerTransform
import java.util.concurrent.TimeUnit

/*
 * FOTOĞRAF GEÇİŞİ: Listede dokunulan kartın fotoğrafı büyüyerek detay ekranındaki fotoğraf kartına dönüşür,
 * geri dönünce listedeki yerine küçülür ("shared element transition").
 *
 * Eşleşme, iki ekrandaki View'a verilen aynı transitionName ile kurulur.
 */

private const val ARG_TRANSITION = "photoTransition"
private const val DURATION_MS = 320L
/** Fotoğraf bu sürede hazır olmazsa geçiş beklemeden başlar. */
private const val MAX_WAIT_MS = 300L

/** Detay ekranını [photo] fotoğrafından büyüyerek açar. */
fun Fragment.openPlaceDetail(@IdRes action: Int, placeId: Long, photo: View) {
    val nav = findNavController()
    if (nav.currentDestination?.getAction(action) == null) return // Çift dokunma: ekran zaten açılıyor
    exitTransition = Hold().setDuration(DURATION_MS) // Liste, fotoğraf büyürken yerinde dursun
    nav.navigate(
        action,
        bundleOf("placeId" to placeId, ARG_TRANSITION to photo.transitionName),
        null,
        FragmentNavigatorExtras(photo to photo.transitionName)
    )
}

/** Liste ekranı: detaydan dönülüyorsa kartlar yerleşene kadar geçişi bekletir (onViewCreated'da çağrılır). */
fun Fragment.waitForListOnReturn() {
    if (exitTransition != null) postponeEnterTransition(MAX_WAIT_MS, TimeUnit.MILLISECONDS)
}

/** Liste ekranı: kartlar hazır, bekleyen geri dönüş geçişini başlatır. */
fun Fragment.onListReady(list: View) {
    if (exitTransition == null) return
    list.doOnPreDraw {
        startPostponedEnterTransition()
        exitTransition = null // Sekme değiştirirken bu geçiş kullanılmasın
    }
}

/** Detay ekranı: onCreate'te çağrılır; fotoğraf geçişiyle açılmadıysa hiçbir şey yapmaz. */
fun Fragment.setupPhotoTransition() {
    if (arguments?.getString(ARG_TRANSITION) == null) return
    val corner = 34 * resources.displayMetrics.density // ShapeAppearance.SocialCity.PhotoCard
    val card = ShapeAppearanceModel.builder().setAllCornerSizes(corner).build()
    sharedElementEnterTransition = photoTransform().apply { endShapeAppearanceModel = card }
    sharedElementReturnTransition = photoTransform().apply { startShapeAppearanceModel = card }
    enterTransition = Fade().setDuration(DURATION_MS)
    returnTransition = Fade().setDuration(DURATION_MS / 2)
}

/** Detay ekranı: hedef fotoğrafı eşleştirir ve ilk fotoğraf yüklenene kadar bekler (onViewCreated'da çağrılır). */
fun Fragment.bindPhotoTransition(photo: View, savedInstanceState: Bundle?) {
    val name = arguments?.getString(ARG_TRANSITION) ?: return
    photo.transitionName = name
    if (savedInstanceState == null) postponeEnterTransition(MAX_WAIT_MS, TimeUnit.MILLISECONDS)
}

private fun photoTransform() = MaterialContainerTransform().apply {
    drawingViewId = R.id.nav_host
    duration = DURATION_MS
    scrimColor = Color.TRANSPARENT
    fadeMode = MaterialContainerTransform.FADE_MODE_CROSS
    setAllContainerColors(Color.TRANSPARENT)
}

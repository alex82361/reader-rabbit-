package com.readerrabbit.scenes

import android.util.Log

const val TAG_SCENE_MGR = "SceneManager"

/**
 * Scene management system — switches cleanly between the menu and active
 * game screens. Uses a simple single-scene replacement model.
 */
class SceneManager {

    private var current: Scene? = null
    private var currentName: String = ""

    /** Set the active scene, hiding the previous one. */
    fun show(scene: Scene, name: String = scene::class.java.name) {
        current?.onHide()
        current = scene
        currentName = name
        current?.onShow()
        Log.i(TAG_SCENE_MGR, "Scene -> $name")
    }

    /** Get the active scene (null until one is shown). */
    val currentScene: Scene? get() = current

    /** Name of the active scene for debugging / UI. */
    val activeSceneName: String get() = currentName

    fun release() {
        current?.onHide()
        current = null
    }
}

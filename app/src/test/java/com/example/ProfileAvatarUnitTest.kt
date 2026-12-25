package com.example

import com.example.constants.Translations
import com.example.utils.ProfileAvatarHelper
import com.example.utils.SquareCropRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileAvatarUnitTest {

    @Test
    fun `getInitialLetter extracts uppercase first letter or falls back to V`() {
        assertEquals("A", ProfileAvatarHelper.getInitialLetter("ananya"))
        assertEquals("R", ProfileAvatarHelper.getInitialLetter("  riya "))
        assertEquals("V", ProfileAvatarHelper.getInitialLetter(""))
        assertEquals("V", ProfileAvatarHelper.getInitialLetter("   "))
        assertEquals("S", ProfileAvatarHelper.getInitialLetter("🌸 sara"))
    }

    @Test
    fun `calculateSquareCropRect center crops landscape and portrait images`() {
        assertEquals(SquareCropRect(left = 200, top = 0, size = 600), ProfileAvatarHelper.calculateSquareCropRect(1000, 600))
        assertEquals(SquareCropRect(left = 0, top = 150, size = 500), ProfileAvatarHelper.calculateSquareCropRect(500, 800))
        assertEquals(SquareCropRect(left = 0, top = 0, size = 400), ProfileAvatarHelper.calculateSquareCropRect(400, 400))
        assertEquals(SquareCropRect(left = 0, top = 0, size = 0), ProfileAvatarHelper.calculateSquareCropRect(0, 400))
    }

    @Test
    fun `preset avatars include water drop and nature icons so real photo is never forced`() {
        assertTrue(ProfileAvatarHelper.PRESET_AVATARS.contains("💧"))
        assertTrue(ProfileAvatarHelper.PRESET_AVATARS.contains("🌸"))
        assertTrue(ProfileAvatarHelper.PRESET_AVATARS.size >= 6)
    }

    @Test
    fun `storage keys and file name match specification`() {
        assertEquals("profile.jpg", ProfileAvatarHelper.PROFILE_FILE_NAME)
        assertEquals("profile_photo_path", ProfileAvatarHelper.KEY_PROFILE_PHOTO_PATH)
        assertFalse(ProfileAvatarHelper.hasSavedProfilePhoto(null))
        assertFalse(ProfileAvatarHelper.hasSavedProfilePhoto(""))
        assertFalse(ProfileAvatarHelper.hasSavedProfilePhoto("/nonexistent/path/profile.jpg"))
    }

    @Test
    fun `profile avatar translations exist across all supported languages`() {
        val keys = listOf(
            "profile_photo_title",
            "profile_option_avatar",
            "profile_option_gallery",
            "profile_option_camera",
            "profile_option_initials",
            "profile_camera_denied_title",
            "profile_camera_denied_body"
        )
        for (lang in Translations.languages) {
            for (key in keys) {
                val value = Translations.t(key, lang)
                assertTrue("Missing translation for $key in $lang", value != key && value.isNotBlank())
            }
        }
    }
}

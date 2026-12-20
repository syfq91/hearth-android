package com.hearth.android.core.api

import com.hearth.android.core.api.generated.models.ImageResponse
import com.hearth.android.core.api.generated.models.LibraryFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryFolderMappingTest {
    @Test
    fun `maps folder with poster url`() {
        val folder =
            LibraryFolder(
                itemCount = 12,
                name = "Sci-Fi",
                path = "Fiction/Sci-Fi",
                poster =
                    ImageResponse(
                        height = 900,
                        id = "img-1",
                        kind = "poster",
                        url = "/api/v1/images/img-1",
                        width = 600,
                    ),
            )

        val mapped = folder.toLibraryFolderItem("https://hearth.local")

        assertEquals("Sci-Fi", mapped.name)
        assertEquals("Fiction/Sci-Fi", mapped.path)
        assertEquals(12, mapped.itemCount)
        assertEquals("https://hearth.local/api/v1/images/img-1?width=400", mapped.imageUrl)
    }

    @Test
    fun `maps folder without poster to null imageUrl`() {
        val folder =
            LibraryFolder(
                itemCount = 0,
                name = "Empty",
                path = "Empty",
                poster = null,
            )

        val mapped = folder.toLibraryFolderItem("https://hearth.local")

        assertEquals("Empty", mapped.name)
        assertEquals("Empty", mapped.path)
        assertEquals(0, mapped.itemCount)
        assertNull(mapped.imageUrl)
    }
}

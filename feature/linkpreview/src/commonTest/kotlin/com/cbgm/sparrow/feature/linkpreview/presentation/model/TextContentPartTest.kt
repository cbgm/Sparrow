package com.cbgm.sparrow.feature.linkpreview.presentation.model

import kotlin.test.Test
import kotlin.test.assertEquals

class TextContentPartTest {
    @Test
    fun preservesTextAndLinkOrder() {
        val parts =
            "Before https://example.com/a between https://example.org/b after"
                .toTextContentParts()

        assertEquals(
            listOf(
                TextContentPart.Text("Before"),
                TextContentPart.LinkPreview("https://example.com/a"),
                TextContentPart.Text("between"),
                TextContentPart.LinkPreview("https://example.org/b"),
                TextContentPart.Text("after")
            ),
            parts
        )
    }

    @Test
    fun trailingPunctuationStaysText() {
        val parts = "See https://example.com/test, please.".toTextContentParts()

        assertEquals(
            listOf(
                TextContentPart.Text("See"),
                TextContentPart.LinkPreview("https://example.com/test"),
                TextContentPart.Text(", please.")
            ),
            parts
        )
    }

    @Test
    fun aLineBreakAfterALinkStartsNoEmptyLine() {
        val parts = "Look at this:\nhttps://example.com/a\n\nand tell me".toTextContentParts()

        assertEquals(
            listOf(
                TextContentPart.Text("Look at this:"),
                TextContentPart.LinkPreview("https://example.com/a"),
                TextContentPart.Text("and tell me")
            ),
            parts
        )
    }

    @Test
    fun onlySpaceBetweenTwoLinksLeavesNoPart() {
        val parts = "https://example.com/a https://example.org/b".toTextContentParts()

        assertEquals(
            listOf(
                TextContentPart.LinkPreview("https://example.com/a"),
                TextContentPart.LinkPreview("https://example.org/b")
            ),
            parts
        )
    }

    @Test
    fun spacesAwayFromLinksStay() {
        val parts = "  two  spaces  https://example.com/a".toTextContentParts()

        assertEquals(
            listOf(
                TextContentPart.Text("  two  spaces"),
                TextContentPart.LinkPreview("https://example.com/a")
            ),
            parts
        )
    }
}

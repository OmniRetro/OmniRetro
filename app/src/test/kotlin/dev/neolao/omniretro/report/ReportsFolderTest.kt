package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class ReportsFolderTest {
    @Test
    fun `the folder the file provider shares is the folder the reports are kept in`() {
        val xml = File("src/main/res/xml/shared_files.xml")
        val paths =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(
                    xml,
                ).getElementsByTagName("files-path")
        val shared =
            (0 until paths.length).map {
                paths
                    .item(it)
                    .attributes
                    .getNamedItem("path")
                    .nodeValue
            }
        assertEquals(listOf(reportsDirOf(File("files")).name + "/"), shared)
    }
}

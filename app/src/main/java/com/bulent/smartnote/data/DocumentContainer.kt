package com.bulent.smartnote.data

import com.bulent.smartnote.core.database.SmartnoteDatabase
import com.bulent.smartnote.document.CreateNotebookUseCase
import com.bulent.smartnote.document.CreatePageUseCase
import com.bulent.smartnote.document.DeleteFolderUseCase
import com.bulent.smartnote.document.FolderRepository
import com.bulent.smartnote.document.NotebookRepository
import com.bulent.smartnote.document.PageRepository
import com.bulent.smartnote.document.PdfAnnotationRepository
import com.bulent.smartnote.document.QuickNoteUseCase
import com.bulent.smartnote.document.RecognitionRepository
import com.bulent.smartnote.document.ReorderPagesUseCase
import com.bulent.smartnote.document.StrokeRepository
import com.bulent.smartnote.document.TrashUseCase
import com.bulent.smartnote.search.SearchEngine
import com.bulent.smartnote.search.SearchIndexer
import com.bulent.smartnote.search.SearchSource

/** `:document` ve `:search` modüllerinin nesnelerini tek yerden üretir. */
class DocumentContainer(database: SmartnoteDatabase) {

    val notebooks = NotebookRepository(database.notebookDao(), database.pageDao())
    val folders = FolderRepository(database.folderDao())
    val pages = PageRepository(database.pageDao(), database.layerDao())
    val strokes = StrokeRepository(database.strokeDao())
    val recognitions = RecognitionRepository(database.recognitionDao())
    val pdfAnnotations = PdfAnnotationRepository(database.pdfAnnotationDao())

    val searchIndexer = SearchIndexer(database.searchDao())
    val searchEngine = SearchEngine(database.searchDao())

    val createNotebook = CreateNotebookUseCase(notebooks, pages)
    val createPage = CreatePageUseCase(pages)
    val reorderPages = ReorderPagesUseCase(pages)
    val trash = TrashUseCase(notebooks)
    val deleteFolder = DeleteFolderUseCase(folders, notebooks)
    val quickNote = QuickNoteUseCase(notebooks, pages) { pageId, text ->
        searchIndexer.replaceSource(pageId, SearchSource.TYPED, text)
    }
}

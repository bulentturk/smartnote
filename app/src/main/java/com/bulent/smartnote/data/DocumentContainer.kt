package com.bulent.smartnote.data

import com.bulent.smartnote.core.database.SmartnoteDatabase
import com.bulent.smartnote.document.CreateNotebookUseCase
import com.bulent.smartnote.document.CreatePageUseCase
import com.bulent.smartnote.document.NotebookRepository
import com.bulent.smartnote.document.PageRepository
import com.bulent.smartnote.document.RecognitionRepository
import com.bulent.smartnote.document.ReorderPagesUseCase
import com.bulent.smartnote.document.StrokeRepository
import com.bulent.smartnote.document.TrashUseCase

/** `:document` modülünün nesnelerini tek yerden üretir. */
class DocumentContainer(database: SmartnoteDatabase) {

    val notebooks = NotebookRepository(database.notebookDao(), database.pageDao())
    val pages = PageRepository(database.pageDao(), database.layerDao())
    val strokes = StrokeRepository(database.strokeDao())
    val recognitions = RecognitionRepository(database.recognitionDao())

    val createNotebook = CreateNotebookUseCase(notebooks, pages)
    val createPage = CreatePageUseCase(pages)
    val reorderPages = ReorderPagesUseCase(pages)
    val trash = TrashUseCase(notebooks)
}

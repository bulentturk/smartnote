package com.bulent.smartnote.document

import com.bulent.smartnote.core.database.entity.FolderEntity
import com.bulent.smartnote.core.database.entity.LayerEntity
import com.bulent.smartnote.core.database.entity.NotebookEntity
import com.bulent.smartnote.core.database.entity.PageEntity
import com.bulent.smartnote.core.database.entity.RecognitionResultEntity
import com.bulent.smartnote.core.database.entity.StrokeEntity
import com.bulent.smartnote.core.model.Folder
import com.bulent.smartnote.core.model.Layer
import com.bulent.smartnote.core.model.Notebook
import com.bulent.smartnote.core.model.Page
import com.bulent.smartnote.core.model.RecognitionRecord
import com.bulent.smartnote.core.model.Stroke

/*
 * Veritabanı varlıkları ile alan modelleri arasındaki dönüşümler.
 * Katmanlar arasında yalnızca modeller dolaşır; varlıklar `:core:database` içinde kalır.
 */

internal fun NotebookEntity.toModel(): Notebook = Notebook(
    id = id,
    title = title,
    createdAt = createdAt,
    updatedAt = updatedAt,
    kind = kind,
    folderId = folderId,
    coverRef = coverRef,
    isEncrypted = isEncrypted,
    isFavorite = isFavorite,
    deletedAt = deletedAt,
    archivedAt = archivedAt,
)

internal fun Notebook.toEntity(): NotebookEntity = NotebookEntity(
    id = id,
    title = title,
    coverRef = coverRef,
    folderId = folderId,
    kind = kind,
    isEncrypted = isEncrypted,
    isFavorite = isFavorite,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    archivedAt = archivedAt,
)

internal fun FolderEntity.toModel(): Folder = Folder(
    id = id,
    title = title,
    createdAt = createdAt,
    updatedAt = updatedAt,
    parentId = parentId,
)

internal fun Folder.toEntity(): FolderEntity = FolderEntity(
    id = id,
    title = title,
    parentId = parentId,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun PageEntity.toModel(): Page = Page(
    id = id,
    notebookId = notebookId,
    position = position,
    templateId = templateId,
    widthPx = widthPx,
    heightPx = heightPx,
    createdAt = createdAt,
    updatedAt = updatedAt,
    cameraJson = cameraJson,
    version = version,
    typedText = typedText,
    backgroundRef = backgroundRef,
    plannerDate = plannerDate,
)

internal fun Page.toEntity(): PageEntity = PageEntity(
    id = id,
    notebookId = notebookId,
    position = position,
    templateId = templateId,
    widthPx = widthPx,
    heightPx = heightPx,
    cameraJson = cameraJson,
    version = version,
    createdAt = createdAt,
    updatedAt = updatedAt,
    typedText = typedText,
    backgroundRef = backgroundRef,
    plannerDate = plannerDate,
)

internal fun LayerEntity.toModel(): Layer = Layer(
    id = id,
    pageId = pageId,
    z = z,
    isLocked = isLocked,
    opacity = opacity,
)

internal fun Layer.toEntity(): LayerEntity = LayerEntity(
    id = id,
    pageId = pageId,
    z = z,
    isLocked = isLocked,
    opacity = opacity,
)

internal fun StrokeEntity.toModel(): Stroke = Stroke(
    id = id,
    pageId = pageId,
    layerId = layerId,
    tool = tool,
    colorArgb = colorArgb,
    widthPx = width,
    points = points,
    z = z,
    opacity = opacity,
    pressureCurve = pressureCurve,
)

internal fun RecognitionResultEntity.toModel(): RecognitionRecord = RecognitionRecord(
    id = id,
    pageId = pageId,
    text = text,
    languageTag = languageTag,
    confidence = confidence,
    recognizerVersion = recognizerVer,
    createdAt = createdAt,
)

internal fun Stroke.toEntity(): StrokeEntity = StrokeEntity(
    id = id,
    pageId = pageId,
    layerId = layerId,
    tool = tool,
    colorArgb = colorArgb,
    width = widthPx,
    opacity = opacity,
    pressureCurve = pressureCurve,
    points = points,
    pointCount = pointCount,
    bbox = bounds,
    z = z,
    deletedAt = null,
    createdAt = System.currentTimeMillis(),
)

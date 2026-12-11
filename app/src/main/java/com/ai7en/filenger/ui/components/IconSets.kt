package com.ai7en.filenger.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.twotone.ArrowBack
import androidx.compose.material.icons.automirrored.twotone.InsertDriveFile
import androidx.compose.material.icons.automirrored.twotone.OpenInNew
import androidx.compose.material.icons.automirrored.twotone.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.twotone.Add
import androidx.compose.material.icons.twotone.ArrowDownward
import androidx.compose.material.icons.twotone.ArrowUpward
import androidx.compose.material.icons.twotone.Audiotrack
import androidx.compose.material.icons.twotone.Autorenew
import androidx.compose.material.icons.twotone.Check
import androidx.compose.material.icons.twotone.Close
import androidx.compose.material.icons.twotone.Cloud
import androidx.compose.material.icons.twotone.Code
import androidx.compose.material.icons.twotone.ContentCopy
import androidx.compose.material.icons.twotone.ContentCut
import androidx.compose.material.icons.twotone.ContentPaste
import androidx.compose.material.icons.twotone.CreateNewFolder
import androidx.compose.material.icons.twotone.Delete
import androidx.compose.material.icons.twotone.DeleteForever
import androidx.compose.material.icons.twotone.Description
import androidx.compose.material.icons.twotone.DonutLarge
import androidx.compose.material.icons.twotone.DriveFileRenameOutline
import androidx.compose.material.icons.twotone.Folder
import androidx.compose.material.icons.twotone.FolderZip
import androidx.compose.material.icons.twotone.Image
import androidx.compose.material.icons.twotone.Lan
import androidx.compose.material.icons.twotone.MoreVert
import androidx.compose.material.icons.twotone.Movie
import androidx.compose.material.icons.twotone.PictureAsPdf
import androidx.compose.material.icons.twotone.Refresh
import androidx.compose.material.icons.twotone.RestoreFromTrash
import androidx.compose.material.icons.twotone.Save
import androidx.compose.material.icons.twotone.Search
import androidx.compose.material.icons.twotone.Settings
import androidx.compose.material.icons.twotone.Storage
import androidx.compose.material.icons.twotone.Unarchive
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.ai7en.filenger.data.IconSet
import com.ai7en.filenger.ui.theme.LocalIconSet

/**
 * Наборы значков (Duotone, Rounded, Outlined, Filled). В коде везде стоят двухтоновые векторы,
 * а при отрисовке они подменяются на одноимённые из выбранного набора.
 */
private val table: Map<String, Array<ImageVector>> = mapOf(
        "Add" to arrayOf(Icons.TwoTone.Add, Icons.Rounded.Add, Icons.Outlined.Add, Icons.Filled.Add),
        "ArrowDownward" to arrayOf(Icons.TwoTone.ArrowDownward, Icons.Rounded.ArrowDownward, Icons.Outlined.ArrowDownward, Icons.Filled.ArrowDownward),
        "ArrowUpward" to arrayOf(Icons.TwoTone.ArrowUpward, Icons.Rounded.ArrowUpward, Icons.Outlined.ArrowUpward, Icons.Filled.ArrowUpward),
        "Audiotrack" to arrayOf(Icons.TwoTone.Audiotrack, Icons.Rounded.Audiotrack, Icons.Outlined.Audiotrack, Icons.Filled.Audiotrack),
        "Autorenew" to arrayOf(Icons.TwoTone.Autorenew, Icons.Rounded.Autorenew, Icons.Outlined.Autorenew, Icons.Filled.Autorenew),
        "Check" to arrayOf(Icons.TwoTone.Check, Icons.Rounded.Check, Icons.Outlined.Check, Icons.Filled.Check),
        "Close" to arrayOf(Icons.TwoTone.Close, Icons.Rounded.Close, Icons.Outlined.Close, Icons.Filled.Close),
        "Cloud" to arrayOf(Icons.TwoTone.Cloud, Icons.Rounded.Cloud, Icons.Outlined.Cloud, Icons.Filled.Cloud),
        "Code" to arrayOf(Icons.TwoTone.Code, Icons.Rounded.Code, Icons.Outlined.Code, Icons.Filled.Code),
        "ContentCopy" to arrayOf(Icons.TwoTone.ContentCopy, Icons.Rounded.ContentCopy, Icons.Outlined.ContentCopy, Icons.Filled.ContentCopy),
        "ContentCut" to arrayOf(Icons.TwoTone.ContentCut, Icons.Rounded.ContentCut, Icons.Outlined.ContentCut, Icons.Filled.ContentCut),
        "ContentPaste" to arrayOf(Icons.TwoTone.ContentPaste, Icons.Rounded.ContentPaste, Icons.Outlined.ContentPaste, Icons.Filled.ContentPaste),
        "CreateNewFolder" to arrayOf(Icons.TwoTone.CreateNewFolder, Icons.Rounded.CreateNewFolder, Icons.Outlined.CreateNewFolder, Icons.Filled.CreateNewFolder),
        "Delete" to arrayOf(Icons.TwoTone.Delete, Icons.Rounded.Delete, Icons.Outlined.Delete, Icons.Filled.Delete),
        "DeleteForever" to arrayOf(Icons.TwoTone.DeleteForever, Icons.Rounded.DeleteForever, Icons.Outlined.DeleteForever, Icons.Filled.DeleteForever),
        "Description" to arrayOf(Icons.TwoTone.Description, Icons.Rounded.Description, Icons.Outlined.Description, Icons.Filled.Description),
        "DonutLarge" to arrayOf(Icons.TwoTone.DonutLarge, Icons.Rounded.DonutLarge, Icons.Outlined.DonutLarge, Icons.Filled.DonutLarge),
        "DriveFileRenameOutline" to arrayOf(Icons.TwoTone.DriveFileRenameOutline, Icons.Rounded.DriveFileRenameOutline, Icons.Outlined.DriveFileRenameOutline, Icons.Filled.DriveFileRenameOutline),
        "Folder" to arrayOf(Icons.TwoTone.Folder, Icons.Rounded.Folder, Icons.Outlined.Folder, Icons.Filled.Folder),
        "FolderZip" to arrayOf(Icons.TwoTone.FolderZip, Icons.Rounded.FolderZip, Icons.Outlined.FolderZip, Icons.Filled.FolderZip),
        "Image" to arrayOf(Icons.TwoTone.Image, Icons.Rounded.Image, Icons.Outlined.Image, Icons.Filled.Image),
        "Lan" to arrayOf(Icons.TwoTone.Lan, Icons.Rounded.Lan, Icons.Outlined.Lan, Icons.Filled.Lan),
        "MoreVert" to arrayOf(Icons.TwoTone.MoreVert, Icons.Rounded.MoreVert, Icons.Outlined.MoreVert, Icons.Filled.MoreVert),
        "Movie" to arrayOf(Icons.TwoTone.Movie, Icons.Rounded.Movie, Icons.Outlined.Movie, Icons.Filled.Movie),
        "PictureAsPdf" to arrayOf(Icons.TwoTone.PictureAsPdf, Icons.Rounded.PictureAsPdf, Icons.Outlined.PictureAsPdf, Icons.Filled.PictureAsPdf),
        "Refresh" to arrayOf(Icons.TwoTone.Refresh, Icons.Rounded.Refresh, Icons.Outlined.Refresh, Icons.Filled.Refresh),
        "RestoreFromTrash" to arrayOf(Icons.TwoTone.RestoreFromTrash, Icons.Rounded.RestoreFromTrash, Icons.Outlined.RestoreFromTrash, Icons.Filled.RestoreFromTrash),
        "Save" to arrayOf(Icons.TwoTone.Save, Icons.Rounded.Save, Icons.Outlined.Save, Icons.Filled.Save),
        "Search" to arrayOf(Icons.TwoTone.Search, Icons.Rounded.Search, Icons.Outlined.Search, Icons.Filled.Search),
        "Settings" to arrayOf(Icons.TwoTone.Settings, Icons.Rounded.Settings, Icons.Outlined.Settings, Icons.Filled.Settings),
        "Storage" to arrayOf(Icons.TwoTone.Storage, Icons.Rounded.Storage, Icons.Outlined.Storage, Icons.Filled.Storage),
        "Unarchive" to arrayOf(Icons.TwoTone.Unarchive, Icons.Rounded.Unarchive, Icons.Outlined.Unarchive, Icons.Filled.Unarchive),
        "ArrowBack" to arrayOf(Icons.AutoMirrored.TwoTone.ArrowBack, Icons.AutoMirrored.Rounded.ArrowBack, Icons.AutoMirrored.Outlined.ArrowBack, Icons.AutoMirrored.Filled.ArrowBack),
        "InsertDriveFile" to arrayOf(Icons.AutoMirrored.TwoTone.InsertDriveFile, Icons.AutoMirrored.Rounded.InsertDriveFile, Icons.AutoMirrored.Outlined.InsertDriveFile, Icons.AutoMirrored.Filled.InsertDriveFile),
        "OpenInNew" to arrayOf(Icons.AutoMirrored.TwoTone.OpenInNew, Icons.AutoMirrored.Rounded.OpenInNew, Icons.AutoMirrored.Outlined.OpenInNew, Icons.AutoMirrored.Filled.OpenInNew),
        "Sort" to arrayOf(Icons.AutoMirrored.TwoTone.Sort, Icons.AutoMirrored.Rounded.Sort, Icons.AutoMirrored.Outlined.Sort, Icons.AutoMirrored.Filled.Sort),
)

private fun ImageVector.inSet(set: IconSet): ImageVector {
    if (set == IconSet.Duotone) return this
    val variants = table[name.substringAfterLast('.')] ?: return this
    // Solid — те же залитые значки, но без градиента (см. GradientIcon).
    return variants[if (set == IconSet.Solid) 3 else set.ordinal]
}

/** Замена material3.Icon: учитывает выбранный набор значков. */
@Composable
fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    androidx.compose.material3.Icon(imageVector.inSet(LocalIconSet.current), contentDescription, modifier, tint)
}

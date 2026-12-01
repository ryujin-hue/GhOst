package dev.ghost.core.database.mapper

import dev.ghost.core.database.entity.AppInfoEntity
import dev.ghost.core.database.entity.InstanceEntity
import dev.ghost.core.database.entity.LiveViewSessionEntity
import dev.ghost.core.database.entity.NotificationEventEntity
import dev.ghost.core.database.entity.WebhookConfigEntity
import dev.ghost.core.model.AppInfo
import dev.ghost.core.model.Instance
import dev.ghost.core.model.LiveViewSession
import dev.ghost.core.model.NotificationEvent
import dev.ghost.core.model.WebhookConfig

fun InstanceEntity.toDomain(): Instance = Instance(
    id = id,
    packageName = packageName,
    appLabel = appLabel,
    userHandle = userHandle,
    cloneIndex = cloneIndex,
    status = status,
    groupId = groupId,
    displayName = displayName,
    dataDir = dataDir,
    createdAt = createdAt,
    lastStartedAt = lastStartedAt,
    lastStoppedAt = lastStoppedAt,
    crashCount = crashCount,
    autoRestart = autoRestart,
    maxAutoRestarts = maxAutoRestarts,
    pinned = pinned,
    isLocked = isLocked
)

fun Instance.toEntity(): InstanceEntity = InstanceEntity(
    id = id,
    packageName = packageName,
    appLabel = appLabel,
    userHandle = userHandle,
    cloneIndex = cloneIndex,
    status = status,
    groupId = groupId,
    displayName = displayName,
    dataDir = dataDir,
    createdAt = createdAt,
    lastStartedAt = lastStartedAt,
    lastStoppedAt = lastStoppedAt,
    crashCount = crashCount,
    autoRestart = autoRestart,
    maxAutoRestarts = maxAutoRestarts,
    pinned = pinned,
    isLocked = isLocked
)

fun AppInfoEntity.toDomain(): AppInfo = AppInfo(
    packageName = packageName,
    label = label,
    versionName = versionName,
    versionCode = versionCode,
    minSdk = minSdk,
    targetSdk = targetSdk,
    nativeAbis = nativeAbis,
    isSystemApp = isSystemApp,
    installedAt = installedAt,
    iconPath = iconPath
)

fun AppInfo.toEntity(): AppInfoEntity = AppInfoEntity(
    packageName = packageName,
    label = label,
    versionName = versionName,
    versionCode = versionCode,
    minSdk = minSdk,
    targetSdk = targetSdk,
    nativeAbis = nativeAbis,
    isSystemApp = isSystemApp,
    installedAt = installedAt,
    iconPath = iconPath
)

fun NotificationEventEntity.toDomain(): NotificationEvent = NotificationEvent(
    id = id,
    eventType = eventType,
    instanceId = instanceId,
    webhookId = webhookId,
    appLabel = appLabel,
    title = title,
    description = description,
    color = color,
    payloadJson = payloadJson,
    status = status,
    attempts = attempts,
    nextAttemptAt = nextAttemptAt,
    createdAt = createdAt,
    sentAt = sentAt,
    lastError = lastError
)

fun NotificationEvent.toEntity(): NotificationEventEntity = NotificationEventEntity(
    id = id,
    eventType = eventType,
    instanceId = instanceId,
    webhookId = webhookId,
    appLabel = appLabel,
    title = title,
    description = description,
    color = color,
    payloadJson = payloadJson,
    status = status,
    attempts = attempts,
    nextAttemptAt = nextAttemptAt,
    createdAt = createdAt,
    sentAt = sentAt,
    lastError = lastError
)

fun WebhookConfigEntity.toDomain(): WebhookConfig = WebhookConfig(
    id = id,
    label = label,
    encryptedUrl = encryptedUrl,
    urlHint = urlHint,
    isEnabled = isEnabled,
    enabledEvents = enabledEvents,
    rateLimitPerMinute = rateLimitPerMinute,
    maxRetries = maxRetries,
    lastSuccessAt = lastSuccessAt,
    lastErrorAt = lastErrorAt,
    lastErrorMessage = lastErrorMessage
)

fun WebhookConfig.toEntity(): WebhookConfigEntity = WebhookConfigEntity(
    id = id,
    label = label,
    encryptedUrl = encryptedUrl,
    urlHint = urlHint,
    isEnabled = isEnabled,
    enabledEvents = enabledEvents,
    rateLimitPerMinute = rateLimitPerMinute,
    maxRetries = maxRetries,
    lastSuccessAt = lastSuccessAt,
    lastErrorAt = lastErrorAt,
    lastErrorMessage = lastErrorMessage
)

fun LiveViewSessionEntity.toDomain(): LiveViewSession = LiveViewSession(
    id = id,
    instanceId = instanceId,
    displayId = displayId,
    width = width,
    height = height,
    densityDpi = densityDpi,
    fps = fps,
    startedAt = startedAt,
    endedAt = endedAt,
    isPaused = isPaused,
    inputEvents = inputEvents
)

fun LiveViewSession.toEntity(): LiveViewSessionEntity = LiveViewSessionEntity(
    id = id,
    instanceId = instanceId,
    displayId = displayId,
    width = width,
    height = height,
    densityDpi = densityDpi,
    fps = fps,
    startedAt = startedAt,
    endedAt = endedAt,
    isPaused = isPaused,
    inputEvents = inputEvents
)

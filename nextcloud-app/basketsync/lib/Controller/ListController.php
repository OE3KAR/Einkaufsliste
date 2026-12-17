<?php

declare(strict_types=1);

namespace OCA\BasketSync\Controller;

use OCA\BasketSync\AppInfo\Application;
use OCA\BasketSync\Service\ListMergeService;
use OCP\AppFramework\Controller;
use OCP\AppFramework\Http;
use OCP\AppFramework\Http\Attribute\NoAdminRequired;
use OCP\AppFramework\Http\JSONResponse;
use OCP\Files\File;
use OCP\Files\Folder;
use OCP\Files\IRootFolder;
use OCP\Files\NotFoundException;
use OCP\IConfig;
use OCP\IL10N;
use OCP\IRequest;
use OCP\IUserSession;

class ListController extends Controller {
    private const DEFAULT_FILE_PATH = '/ShoppingList/family-groceries.json';

    public function __construct(
        IRequest $request,
        private IRootFolder $rootFolder,
        private IUserSession $userSession,
        private IConfig $config,
        private IL10N $l10n,
        private ListMergeService $mergeService
    ) {
        parent::__construct(Application::APP_ID, $request);
    }

    #[NoAdminRequired]
    public function get(): JSONResponse {
        $user = $this->userSession->getUser();
        if ($user === null) {
            return new JSONResponse(['error' => 'Not authenticated'], Http::STATUS_UNAUTHORIZED);
        }

        $userId = $user->getUID();
        $displayName = $user->getDisplayName() ?: $userId;
        $filePath = $this->getUserFilePath($userId);

        try {
            $userFolder = $this->rootFolder->getUserFolder($userId);
            $file = $this->getOrCreateFile($userFolder, $filePath, $userId, $displayName);
            $raw = $file->getContent();
            $doc = json_decode($raw, true);

            if (!is_array($doc)) {
                $doc = $this->mergeService->createStarterDocument($this->l10n->getLanguageCode());
                $file->putContent(json_encode($doc, JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE));
            }

            return new JSONResponse([
                'document' => $doc,
                'etag' => $file->getEtag(),
                'filePath' => $filePath,
            ]);
        } catch (\Throwable $e) {
            return new JSONResponse([
                'error' => $e->getMessage(),
            ], Http::STATUS_INTERNAL_SERVER_ERROR);
        }
    }

    #[NoAdminRequired]
    public function sync(array $document = []): JSONResponse {
        $user = $this->userSession->getUser();
        if ($user === null) {
            return new JSONResponse(['error' => 'Not authenticated'], Http::STATUS_UNAUTHORIZED);
        }

        $userId = $user->getUID();
        $displayName = $user->getDisplayName() ?: $userId;
        $filePath = $this->getUserFilePath($userId);
        $now = (int) round(microtime(true) * 1000);

        try {
            $userFolder = $this->rootFolder->getUserFolder($userId);
            $file = $this->getOrCreateFile($userFolder, $filePath, $userId, $displayName);
            $existingRaw = $file->getContent();
            $existingDoc = json_decode($existingRaw, true);
            if (!is_array($existingDoc)) {
                $existingDoc = $this->mergeService->createStarterDocument($this->l10n->getLanguageCode(), $now);
            }

            $merged = $this->mergeService->merge($document, $existingDoc, $now);

            $collaborators = is_array($merged['collaborators'] ?? null) ? $merged['collaborators'] : [];
            $collaborators[$userId] = [
                'userId' => $userId,
                'displayName' => $displayName,
                'lastSeenAt' => $now,
            ];
            $merged['collaborators'] = $collaborators;

            $encoded = json_encode($merged, JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE);
            $file->putContent($encoded);

            return new JSONResponse([
                'document' => $merged,
                'etag' => $file->getEtag(),
                'filePath' => $filePath,
            ]);
        } catch (\Throwable $e) {
            return new JSONResponse([
                'error' => $e->getMessage(),
            ], Http::STATUS_INTERNAL_SERVER_ERROR);
        }
    }

    #[NoAdminRequired]
    public function config(string $filePath = self::DEFAULT_FILE_PATH): JSONResponse {
        $user = $this->userSession->getUser();
        if ($user === null) {
            return new JSONResponse(['error' => 'Not authenticated'], Http::STATUS_UNAUTHORIZED);
        }

        $normalized = $this->normalizeFilePath($filePath);
        if ($normalized === null) {
            return new JSONResponse(['error' => 'Invalid file path'], Http::STATUS_BAD_REQUEST);
        }

        $this->config->setUserValue($user->getUID(), Application::APP_ID, 'file_path', $normalized);

        return new JSONResponse([
            'filePath' => $normalized,
        ]);
    }

    private function getUserFilePath(string $userId): string {
        $saved = $this->config->getUserValue($userId, Application::APP_ID, 'file_path', self::DEFAULT_FILE_PATH);
        return $this->normalizeFilePath($saved) ?? self::DEFAULT_FILE_PATH;
    }

    private function normalizeFilePath(string $rawPath): ?string {
        $trimmed = trim(str_replace('\\', '/', $rawPath));
        if ($trimmed === '') {
            return self::DEFAULT_FILE_PATH;
        }
        $parts = array_values(array_filter(explode('/', $trimmed), static fn (string $s): bool => $s !== ''));
        foreach ($parts as $part) {
            if ($part === '.' || $part === '..') {
                return null;
            }
        }
        $joined = '/' . implode('/', $parts);
        if (!str_ends_with(strtolower($joined), '.json')) {
            $joined .= '.json';
        }
        return $joined;
    }

    private function getOrCreateFile(Folder $userFolder, string $filePath, string $userId, string $displayName): File {
        $relativePath = ltrim($filePath, '/');
        try {
            $node = $userFolder->get($relativePath);
            if ($node instanceof File) {
                return $node;
            }
        } catch (NotFoundException) {
            // Will create parent directories and file below.
        }

        $segments = explode('/', $relativePath);
        $fileName = array_pop($segments);
        $currentFolder = $userFolder;

        foreach ($segments as $dirName) {
            if ($dirName === '') {
                continue;
            }
            if ($currentFolder->nodeExists($dirName)) {
                $next = $currentFolder->get($dirName);
                if ($next instanceof Folder) {
                    $currentFolder = $next;
                }
            } else {
                $currentFolder = $currentFolder->newFolder($dirName);
            }
        }

        $now = (int) round(microtime(true) * 1000);
        $initial = $this->mergeService->createStarterDocument($this->l10n->getLanguageCode(), $now);
        $initial['collaborators'] = [
            $userId => [
                'userId' => $userId,
                'displayName' => $displayName,
                'lastSeenAt' => $now,
            ],
        ];

        return $currentFolder->newFile(
            $fileName,
            json_encode($initial, JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE)
        );
    }
}

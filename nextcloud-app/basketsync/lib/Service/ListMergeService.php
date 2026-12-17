<?php

declare(strict_types=1);

namespace OCA\BasketSync\Service;

class ListMergeService {
    private const TOMBSTONE_TTL_MS = 30 * 24 * 60 * 60 * 1000;

    public function createStarterDocument(string $lang = 'en', int $nowMs = 0): array {
        $now = $nowMs > 0 ? $nowMs : (int) round(microtime(true) * 1000);
        $isDe = str_starts_with(strtolower($lang), 'de');

        $catalog = $isDe ? [
            $this->staple('staple_milk', 'Milch', 1.0, 'L', 'DAIRY', true, 5, $now),
            $this->staple('staple_eggs', 'Eier', 10.0, 'Stk.', 'DAIRY', true, 5, $now),
            $this->staple('staple_bread', 'Sauerteigbrot', 1.0, 'Laib', 'BAKERY', true, 4, $now),
            $this->staple('staple_bananas', 'Bananen', 1.0, 'Bund', 'PRODUCE', true, 4, $now),
            $this->staple('staple_tomatoes', 'Tomaten', 500.0, 'g', 'PRODUCE', false, 3, $now),
            $this->staple('staple_butter', 'Butter', 250.0, 'g', 'DAIRY', false, 3, $now),
            $this->staple('staple_coffee', 'Kaffeebohnen', 1.0, 'Beutel', 'BEVERAGES', true, 4, $now),
            $this->staple('staple_olive_oil', 'Olivenöl', 1.0, 'Flasche', 'PANTRY', false, 2, $now),
            $this->staple('staple_pasta', 'Nudeln', 500.0, 'g', 'PANTRY', false, 3, $now),
            $this->staple('staple_paper_towels', 'Küchenrolle', 1.0, 'Packung', 'HOUSEHOLD', false, 2, $now),
        ] : [
            $this->staple('staple_milk', 'Milk', 1.0, 'L', 'DAIRY', true, 5, $now),
            $this->staple('staple_eggs', 'Eggs', 12.0, 'pcs', 'DAIRY', true, 5, $now),
            $this->staple('staple_bread', 'Sourdough Bread', 1.0, 'loaf', 'BAKERY', true, 4, $now),
            $this->staple('staple_bananas', 'Bananas', 1.0, 'bunch', 'PRODUCE', true, 4, $now),
            $this->staple('staple_tomatoes', 'Tomatoes', 500.0, 'g', 'PRODUCE', false, 3, $now),
            $this->staple('staple_butter', 'Butter', 250.0, 'g', 'DAIRY', false, 3, $now),
            $this->staple('staple_coffee', 'Coffee Beans', 1.0, 'bag', 'BEVERAGES', true, 4, $now),
            $this->staple('staple_olive_oil', 'Olive Oil', 1.0, 'bottle', 'PANTRY', false, 2, $now),
            $this->staple('staple_pasta', 'Pasta', 500.0, 'g', 'PANTRY', false, 3, $now),
            $this->staple('staple_paper_towels', 'Paper Towels', 1.0, 'pack', 'HOUSEHOLD', false, 2, $now),
        ];

        return [
            'schemaVersion' => 1,
            'listName' => $isDe ? 'Familieneinkauf' : 'Family Groceries',
            'items' => [],
            'catalog' => $catalog,
            'collaborators' => new \stdClass(),
            'lastModifiedAt' => $now,
        ];
    }

    public function merge(array $incoming, array $existing, int $nowMs = 0): array {
        $now = $nowMs > 0 ? $nowMs : (int) round(microtime(true) * 1000);

        $mergedItems = $this->mergeItems(
            $incoming['items'] ?? [],
            $existing['items'] ?? [],
            $now
        );

        $mergedCatalog = $this->mergeCatalog(
            $incoming['catalog'] ?? [],
            $existing['catalog'] ?? [],
            $now
        );

        $mergedCollaborators = $this->mergeCollaborators(
            is_array($incoming['collaborators'] ?? null) ? $incoming['collaborators'] : [],
            is_array($existing['collaborators'] ?? null) ? $existing['collaborators'] : []
        );

        $incomingModified = (int) ($incoming['lastModifiedAt'] ?? 0);
        $existingModified = (int) ($existing['lastModifiedAt'] ?? 0);
        $incomingName = trim((string) ($incoming['listName'] ?? ''));
        $existingName = trim((string) ($existing['listName'] ?? ''));

        $listName = 'Family Groceries';
        if ($incomingModified >= $existingModified && $incomingName !== '') {
            $listName = $incomingName;
        } elseif ($existingName !== '') {
            $listName = $existingName;
        } elseif ($incomingName !== '') {
            $listName = $incomingName;
        }

        return [
            'schemaVersion' => max((int) ($incoming['schemaVersion'] ?? 1), (int) ($existing['schemaVersion'] ?? 1), 1),
            'listName' => $listName,
            'items' => array_values($mergedItems),
            'catalog' => array_values($mergedCatalog),
            'collaborators' => empty($mergedCollaborators) ? new \stdClass() : $mergedCollaborators,
            'lastModifiedAt' => max($incomingModified, $existingModified, $now),
        ];
    }

    private function mergeItems(array $local, array $remote, int $now): array {
        $byId = [];
        foreach ($remote as $item) {
            if (is_array($item) && !empty($item['id'])) {
                $byId[$item['id']] = $item;
            }
        }
        foreach ($local as $localItem) {
            if (!is_array($localItem) || empty($localItem['id'])) {
                continue;
            }
            $id = $localItem['id'];
            if (!isset($byId[$id])) {
                $byId[$id] = $localItem;
            } else {
                $byId[$id] = $this->pickWinnerItem($localItem, $byId[$id]);
            }
        }

        return array_filter($byId, static function (array $item) use ($now): bool {
            $deleted = (bool) ($item['deleted'] ?? false);
            $updatedAt = (int) ($item['updatedAt'] ?? 0);
            return !$deleted || ($now - $updatedAt) < self::TOMBSTONE_TTL_MS;
        });
    }

    private function pickWinnerItem(array $a, array $b): array {
        $aTime = (int) ($a['updatedAt'] ?? 0);
        $bTime = (int) ($b['updatedAt'] ?? 0);
        if ($aTime > $bTime) {
            return $a;
        }
        if ($bTime > $aTime) {
            return $b;
        }
        $aDel = (bool) ($a['deleted'] ?? false);
        $bDel = (bool) ($b['deleted'] ?? false);
        if ($aDel !== $bDel) {
            return $aDel ? $a : $b;
        }
        $aChk = (bool) ($a['checked'] ?? false);
        $bChk = (bool) ($b['checked'] ?? false);
        if ($aChk !== $bChk) {
            return $aChk ? $a : $b;
        }
        return $a;
    }

    private function mergeCatalog(array $local, array $remote, int $now): array {
        $byId = [];
        foreach ($remote as $entry) {
            if (is_array($entry) && !empty($entry['id'])) {
                $byId[$entry['id']] = $entry;
            }
        }
        foreach ($local as $localEntry) {
            if (!is_array($localEntry) || empty($localEntry['id'])) {
                continue;
            }
            $id = $localEntry['id'];
            if (!isset($byId[$id])) {
                $byId[$id] = $localEntry;
            } else {
                $remoteEntry = $byId[$id];
                $lTime = (int) ($localEntry['updatedAt'] ?? 0);
                $rTime = (int) ($remoteEntry['updatedAt'] ?? 0);
                $newer = $lTime >= $rTime ? $localEntry : $remoteEntry;
                $newer['useCount'] = max((int) ($localEntry['useCount'] ?? 0), (int) ($remoteEntry['useCount'] ?? 0));
                $newer['lastUsedAt'] = max((int) ($localEntry['lastUsedAt'] ?? 0), (int) ($remoteEntry['lastUsedAt'] ?? 0));
                $byId[$id] = $newer;
            }
        }

        return array_filter($byId, static function (array $entry) use ($now): bool {
            $deleted = (bool) ($entry['deleted'] ?? false);
            $updatedAt = (int) ($entry['updatedAt'] ?? 0);
            return !$deleted || ($now - $updatedAt) < self::TOMBSTONE_TTL_MS;
        });
    }

    private function mergeCollaborators(array $local, array $remote): array {
        $merged = $remote;
        foreach ($local as $key => $val) {
            if (!is_array($val)) {
                continue;
            }
            $existing = $merged[$key] ?? null;
            if (!is_array($existing) || ((int) ($val['lastSeenAt'] ?? 0)) >= ((int) ($existing['lastSeenAt'] ?? 0))) {
                $merged[$key] = $val;
            }
        }
        return $merged;
    }

    private function staple(
        string $id,
        string $name,
        float $qty,
        string $unit,
        string $category,
        bool $fav,
        int $useCount,
        int $now
    ): array {
        return [
            'id' => $id,
            'name' => $name,
            'defaultQuantity' => $qty,
            'defaultUnit' => $unit,
            'category' => $category,
            'defaultNote' => '',
            'isFavorite' => $fav,
            'useCount' => $useCount,
            'lastUsedAt' => $now,
            'updatedAt' => $now,
            'deleted' => false,
        ];
    }
}

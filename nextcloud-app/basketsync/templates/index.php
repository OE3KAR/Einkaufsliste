<?php
/** @var array $_ */
$userId = $_['userId'] ?? '';
$displayName = $_['displayName'] ?? '';
$filePath = $_['filePath'] ?? '/ShoppingList/family-groceries.json';
$lang = $_['lang'] ?? 'en';
?>
<div id="basketsync-app"
     data-user-id="<?php p($userId); ?>"
     data-display-name="<?php p($displayName); ?>"
     data-file-path="<?php p($filePath); ?>"
     data-lang="<?php p($lang); ?>">
    <div class="bs-loading">Loading Einkaufskörbchen…</div>
</div>

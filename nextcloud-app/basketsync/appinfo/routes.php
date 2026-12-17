<?php

return [
    'routes' => [
        ['name' => 'page#index', 'url' => '/', 'verb' => 'GET'],
        ['name' => 'list#get', 'url' => '/api/list', 'verb' => 'GET'],
        ['name' => 'list#sync', 'url' => '/api/list/sync', 'verb' => 'POST'],
        ['name' => 'list#config', 'url' => '/api/config', 'verb' => 'POST'],
    ],
];

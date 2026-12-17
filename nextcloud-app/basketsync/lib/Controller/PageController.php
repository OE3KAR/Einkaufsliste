<?php

declare(strict_types=1);

namespace OCA\BasketSync\Controller;

use OCA\BasketSync\AppInfo\Application;
use OCP\AppFramework\Controller;
use OCP\AppFramework\Http\Attribute\NoAdminRequired;
use OCP\AppFramework\Http\Attribute\NoCSRFRequired;
use OCP\AppFramework\Http\TemplateResponse;
use OCP\IConfig;
use OCP\IL10N;
use OCP\IRequest;
use OCP\IUserSession;
use OCP\Util;

class PageController extends Controller {
    private const DEFAULT_FILE_PATH = '/ShoppingList/family-groceries.json';

    public function __construct(
        IRequest $request,
        private IUserSession $userSession,
        private IConfig $config,
        private IL10N $l10n
    ) {
        parent::__construct(Application::APP_ID, $request);
    }

    #[NoAdminRequired]
    #[NoCSRFRequired]
    public function index(): TemplateResponse {
        Util::addScript(Application::APP_ID, 'basketsync');
        Util::addStyle(Application::APP_ID, 'basketsync');

        $user = $this->userSession->getUser();
        $userId = $user !== null ? $user->getUID() : '';
        $displayName = $user !== null ? ($user->getDisplayName() ?: $userId) : '';
        $filePath = $userId !== ''
            ? $this->config->getUserValue($userId, Application::APP_ID, 'file_path', self::DEFAULT_FILE_PATH)
            : self::DEFAULT_FILE_PATH;

        return new TemplateResponse(Application::APP_ID, 'index', [
            'userId' => $userId,
            'displayName' => $displayName,
            'filePath' => $filePath,
            'lang' => $this->l10n->getLanguageCode(),
        ]);
    }
}

import Error from "../../utils/Error";
import TextUnitError from "../../utils/TextUnitError";
import TextUnitClient from "../../sdk/TextUnitClient";
import WorkbenchActions from "./WorkbenchActions";
import GitBlameActions from "./GitBlameActions";
import TranslationHistoryActions from "./TranslationHistoryActions";
import AiReviewActions from "./AiReviewActions";

const TextUnitDataSource = {
    performSaveTextUnit: {
        remote(searchResultsStoreState, textUnit) {
            return TextUnitClient.saveTextUnit(textUnit)
                .catch(error => {
                    throw new TextUnitError(Error.IDS.TEXTUNIT_SAVE_FAILED, textUnit);
                });
        },
        success: WorkbenchActions.saveTextUnitSuccess,
        error: WorkbenchActions.saveTextUnitError
    },
    performCheckAndSaveTextUnit: {
        remote(searchResultsStoreState, textUnit) {
            return TextUnitClient.checkTextUnitIntegrity(textUnit)
                .then(checkResult => {
                    if (checkResult && !checkResult.checkResult) {
                        throw new TextUnitError(Error.IDS.TEXTUNIT_CHECK_FAILED, textUnit);
                    }
                    return TextUnitClient.saveTextUnit(textUnit)
                        .then(savedTextUnit => {
                            savedTextUnit.pluralWarnings = checkResult && checkResult.pluralWarnings;
                            return savedTextUnit;
                        })
                        .catch(error => {
                            throw new TextUnitError(Error.IDS.TEXTUNIT_SAVE_FAILED, textUnit);
                        });
                });
        },
        success: WorkbenchActions.checkAndSaveTextUnitSuccess,
        error: WorkbenchActions.checkAndSaveTextUnitError
    },
    deleteTextUnit: {
        remote(searchResultsStoreState, textUnit) {
            return TextUnitClient.deleteCurrentTranslation(textUnit)
                .catch(error => {
                    throw new TextUnitError(Error.IDS.TEXTUNIT_DELETE_FAILED, textUnit);
                });
        },
        success: WorkbenchActions.deleteTextUnitsSuccess,
        error: WorkbenchActions.deleteTextUnitsError
    },

    saveVirtualAssetTextUnit: {
        remote(searchResultsStoreState, textUnit) {
            return TextUnitClient.saveVirtualAssetTextUnit(textUnit)
                .catch(error => {
                    throw new TextUnitError(Error.IDS.VIRTUAL_ASSET_TEXTUNIT_SAVE_FAILED, textUnit);
                });
        },
        success: WorkbenchActions.saveVirtualAssetTextUnitSuccess,
        error: WorkbenchActions.saveVirtualAssetTextUnitError
    },

    getGitBlameInfo: {
        remote(gitBlameStoreState, textUnit) {
            return TextUnitClient.getGitBlameInfo(textUnit);
        },
        success: GitBlameActions.getGitBlameInfoSuccess,
        error: GitBlameActions.getGitBlameInfoError
    },

    getTranslationHistory: {
        remote(translationHistoryStoreState, textUnit) {
            return TextUnitClient.getTranslationHistory(textUnit);
        },
        success: TranslationHistoryActions.getTranslationHistorySuccess,
        error: TranslationHistoryActions.getTranslationHistoryError
    },

    getAiReview: {
        remote(aiReviewStoreState, textUnit) {
            return TextUnitClient.getAiReview(textUnit);
        },
        success: AiReviewActions.getAiReviewSuccess,
        error: AiReviewActions.getAiReviewError
    }
};

export default TextUnitDataSource;

package ecsite.service;

import ecsite.model.User;

/** JWT のユーザー ID から現在のユーザーを引く（ApiInterceptor が使う）。 */
public interface UserFinder {

    /** 存在しなければ null。DB エラーは実行時例外。 */
    User findById(long id);
}
